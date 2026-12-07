package com.societyos.service.impl;

import com.societyos.dto.request.AssignComplaintRequest;
import com.societyos.dto.request.CreateComplaintRequest;
import com.societyos.dto.request.RateComplaintRequest;
import com.societyos.dto.request.UpdateComplaintStatusRequest;
import com.societyos.dto.response.ComplaintHistoryResponse;
import com.societyos.dto.response.ComplaintResponse;
import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.exception.BadRequestException;
import com.societyos.exception.ConflictException;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.*;
import com.societyos.security.SecurityUtils;
import com.societyos.service.ComplaintService;
import com.societyos.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class ComplaintServiceImpl implements ComplaintService {

    private static final Logger log = LoggerFactory.getLogger(ComplaintServiceImpl.class);
    private static final Set<ComplaintStatus> ACTIVE_SLA_STATUSES = Set.of(
            ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS);
    private static final Set<ComplaintStatus> COMPLETED_JOB_STATUSES = Set.of(
            ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED);

    private final ComplaintRepository complaintRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final FlatRepository flatRepository;
    private final ResidentRepository residentRepository;
    private final VendorRepository vendorRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ComplaintServiceImpl(ComplaintRepository complaintRepository,
                                ComplaintHistoryRepository historyRepository,
                                FlatRepository flatRepository,
                                ResidentRepository residentRepository,
                                VendorRepository vendorRepository,
                                UserRepository userRepository,
                                NotificationService notificationService) {
        this.complaintRepository = complaintRepository;
        this.historyRepository = historyRepository;
        this.flatRepository = flatRepository;
        this.residentRepository = residentRepository;
        this.vendorRepository = vendorRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public ComplaintResponse createComplaint(CreateComplaintRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Flat flat = flatRepository.findById(request.flatId())
                .orElseThrow(() -> new ResourceNotFoundException("Flat", "id", request.flatId()));

        verifyFlatResidentOrAdmin(flat.getId(), currentUserId);

        User creator = userRepository.getReferenceById(currentUserId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime slaDueAt = now.plusHours(request.priority().getSlaHours());

        Complaint complaint = Complaint.builder()
                .flat(flat)
                .createdBy(creator)
                .category(request.category())
                .priority(request.priority())
                .title(request.title().trim())
                .description(request.description().trim())
                .status(ComplaintStatus.OPEN)
                .slaDueAt(slaDueAt)
                .slaBreached(false)
                .build();

        Complaint saved = complaintRepository.save(complaint);
        recordHistory(saved, creator, null, ComplaintStatus.OPEN, "Complaint ticket created (SLA: " + request.priority().getSlaHours() + "h)");

        log.info("Created complaint id={} flatId={} priority={} slaDueAt={}",
                saved.getId(), flat.getId(), request.priority(), slaDueAt);

        return ComplaintResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public ComplaintResponse assignVendor(Long complaintId, AssignComplaintRequest request) {
        Complaint complaint = complaintRepository.findWithDetailsById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", complaintId));

        Vendor vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new ResourceNotFoundException("Vendor", "id", request.vendorId()));

        if (vendor.getStatus() != VendorStatus.ACTIVE) {
            throw new BadRequestException("Cannot assign inactive vendor '" + vendor.getName() + "'");
        }

        ComplaintStatus currentStatus = complaint.getStatus();
        if (currentStatus != ComplaintStatus.ASSIGNED && !currentStatus.canTransitionTo(ComplaintStatus.ASSIGNED)) {
            throw new BadRequestException("Cannot assign vendor when complaint is in status " + currentStatus);
        }

        User adminUser = userRepository.getReferenceById(SecurityUtils.getCurrentUserId());
        complaint.setAssignedVendor(vendor);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        Complaint saved = complaintRepository.save(complaint);

        String remarks = (request.remarks() != null && !request.remarks().isBlank())
                ? request.remarks().trim()
                : "Assigned to vendor: " + vendor.getName() + " (" + vendor.getServiceType() + ")";
        recordHistory(saved, adminUser, currentStatus, ComplaintStatus.ASSIGNED, remarks);

        notificationService.sendComplaintStatusChangedNotification(
                saved.getCreatedBy().getId(), saved.getId(), saved.getTitle(),
                currentStatus, ComplaintStatus.ASSIGNED, remarks);

        log.info("Assigned vendor id={} to complaint id={} ({} -> ASSIGNED)",
                vendor.getId(), complaintId, currentStatus);

        return ComplaintResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public ComplaintResponse updateStatus(Long complaintId, UpdateComplaintStatusRequest request) {
        Complaint complaint = complaintRepository.findWithDetailsById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", complaintId));

        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isAdmin = SecurityUtils.hasRole("ROLE_ADMIN");
        ComplaintStatus fromStatus = complaint.getStatus();
        ComplaintStatus targetStatus = request.status();

        if (!isAdmin) {
            verifyComplaintOwnership(complaint, currentUserId);
            if (!(fromStatus == ComplaintStatus.RESOLVED && targetStatus == ComplaintStatus.CLOSED)) {
                throw new AccessDeniedException("Residents can only close a complaint after it has been RESOLVED");
            }
        }

        if (!fromStatus.canTransitionTo(targetStatus)) {
            throw new BadRequestException(
                    "Invalid complaint status transition from " + fromStatus + " to " + targetStatus);
        }

        User actor = userRepository.getReferenceById(currentUserId);
        complaint.setStatus(targetStatus);

        if (targetStatus == ComplaintStatus.RESOLVED) {
            complaint.setResolvedAt(LocalDateTime.now());
            if (request.remarks() != null && !request.remarks().isBlank()) {
                complaint.setResolutionNotes(request.remarks().trim());
            }
        } else if (targetStatus == ComplaintStatus.CLOSED) {
            complaint.setClosedAt(LocalDateTime.now());
        }

        Complaint saved = complaintRepository.save(complaint);

        if (targetStatus == ComplaintStatus.RESOLVED && saved.getAssignedVendor() != null) {
            Vendor vendor = saved.getAssignedVendor();
            long completed = complaintRepository.countByAssignedVendorIdAndStatusIn(
                    vendor.getId(), COMPLETED_JOB_STATUSES);
            vendor.setTotalJobsCompleted((int) completed);
            vendorRepository.save(vendor);
        }

        String remarks = (request.remarks() != null && !request.remarks().isBlank())
                ? request.remarks().trim()
                : "Status changed from " + fromStatus + " to " + targetStatus;
        recordHistory(saved, actor, fromStatus, targetStatus, remarks);

        notificationService.sendComplaintStatusChangedNotification(
                saved.getCreatedBy().getId(), saved.getId(), saved.getTitle(),
                fromStatus, targetStatus, remarks);

        log.info("Updated complaint id={} status: {} -> {}", complaintId, fromStatus, targetStatus);
        return ComplaintResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public ComplaintResponse rateResolution(Long complaintId, RateComplaintRequest request) {
        Complaint complaint = complaintRepository.findWithDetailsById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", complaintId));

        Long currentUserId = SecurityUtils.getCurrentUserId();
        verifyComplaintOwnership(complaint, currentUserId);

        if (complaint.getStatus() != ComplaintStatus.RESOLVED && complaint.getStatus() != ComplaintStatus.CLOSED) {
            throw new BadRequestException("Complaint can only be rated after it is RESOLVED or CLOSED");
        }

        if (complaint.getResidentRating() != null) {
            throw new ConflictException("This complaint has already been rated");
        }

        complaint.setResidentRating(request.rating());
        complaint.setResidentFeedback(request.feedback() != null ? request.feedback().trim() : null);
        Complaint saved = complaintRepository.save(complaint);

        if (saved.getAssignedVendor() != null) {
            Vendor vendor = saved.getAssignedVendor();
            Double avg = complaintRepository.calculateAverageRatingForVendor(vendor.getId());
            if (avg != null) {
                vendor.setAverageRating(BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP));
                vendorRepository.save(vendor);
            }
        }

        log.info("Resident id={} rated complaint id={} with rating={}", currentUserId, complaintId, request.rating());
        return ComplaintResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintById(Long complaintId) {
        Complaint complaint = complaintRepository.findWithDetailsById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", complaintId));

        if (!SecurityUtils.hasRole("ROLE_ADMIN")) {
            verifyComplaintOwnership(complaint, SecurityUtils.getCurrentUserId());
        }

        return ComplaintResponse.fromEntity(complaint);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ComplaintHistoryResponse> getComplaintHistory(Long complaintId) {
        Complaint complaint = complaintRepository.findWithDetailsById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint", "id", complaintId));

        if (!SecurityUtils.hasRole("ROLE_ADMIN")) {
            verifyComplaintOwnership(complaint, SecurityUtils.getCurrentUserId());
        }

        return historyRepository.findByComplaintIdOrderByCreatedAtAsc(complaintId).stream()
                .map(ComplaintHistoryResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ComplaintResponse> getAllComplaints(ComplaintStatus status, ComplaintPriority priority,
                                                    ComplaintCategory category, Long flatId, Pageable pageable) {
        Page<Complaint> page;
        if (status != null && priority != null) {
            page = complaintRepository.findByStatusAndPriority(status, priority, pageable);
        } else if (status != null) {
            page = complaintRepository.findByStatus(status, pageable);
        } else if (priority != null) {
            page = complaintRepository.findByPriority(priority, pageable);
        } else if (category != null) {
            page = complaintRepository.findByCategory(category, pageable);
        } else if (flatId != null) {
            page = complaintRepository.findByFlatId(flatId, pageable);
        } else {
            page = complaintRepository.findAll(pageable);
        }
        return page.map(ComplaintResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ComplaintResponse> getMyComplaints(Pageable pageable) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return complaintRepository.findByCreatedById(currentUserId, pageable)
                .map(ComplaintResponse::fromEntity);
    }

    @Override
    @Transactional
    public int escalateBreachedSlas(LocalDateTime asOf) {
        List<Complaint> breached = complaintRepository
                .findByStatusInAndSlaBreachedFalseAndSlaDueAtBefore(ACTIVE_SLA_STATUSES, asOf);

        if (breached.isEmpty()) {
            return 0;
        }

        User systemActor = userRepository.findByRoles_Name(RoleType.ROLE_ADMIN).stream()
                .findFirst()
                .orElse(null);

        for (Complaint complaint : breached) {
            ComplaintStatus prevStatus = complaint.getStatus();
            complaint.setSlaBreached(true);
            complaint.setStatus(ComplaintStatus.ESCALATED);
            Complaint saved = complaintRepository.save(complaint);

            User actor = systemActor != null ? systemActor : complaint.getCreatedBy();
            recordHistory(saved, actor, prevStatus, ComplaintStatus.ESCALATED,
                    "Automated SLA breach escalation (SLA due at " + complaint.getSlaDueAt() + ")");
        }

        notificationService.sendSlaBreachAlert(breached);
        log.warn("SLA Escalation job escalated {} breached complaint(s) as of {}", breached.size(), asOf);
        return breached.size();
    }

    private void recordHistory(Complaint complaint, User changedBy, ComplaintStatus fromStatus,
                               ComplaintStatus toStatus, String remarks) {
        ComplaintHistory entry = ComplaintHistory.builder()
                .complaint(complaint)
                .changedBy(changedBy)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .remarks(remarks)
                .build();
        historyRepository.save(entry);
    }

    private void verifyFlatResidentOrAdmin(Long flatId, Long userId) {
        if (SecurityUtils.hasRole("ROLE_ADMIN")) {
            return;
        }
        boolean isActiveResident = residentRepository.findByFlatIdAndStatus(flatId, ResidentStatus.ACTIVE)
                .stream()
                .anyMatch(r -> r.getUser().getId().equals(userId));

        if (!isActiveResident) {
            throw new AccessDeniedException("You can only raise complaints for flats you actively occupy");
        }
    }

    private void verifyComplaintOwnership(Complaint complaint, Long userId) {
        if (complaint.getCreatedBy() != null && complaint.getCreatedBy().getId().equals(userId)) {
            return;
        }
        boolean isFlatResident = residentRepository
                .findByFlatIdAndStatus(complaint.getFlat().getId(), ResidentStatus.ACTIVE)
                .stream()
                .anyMatch(r -> r.getUser().getId().equals(userId));

        if (!isFlatResident) {
            throw new AccessDeniedException("You do not have permission to access this complaint");
        }
    }
}
