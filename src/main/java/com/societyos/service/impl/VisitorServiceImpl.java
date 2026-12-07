package com.societyos.service.impl;

import com.societyos.dto.request.PreApproveVisitorRequest;
import com.societyos.dto.request.VerifyCheckInRequest;
import com.societyos.dto.request.VisitorDecisionRequest;
import com.societyos.dto.request.WalkInVisitorRequest;
import com.societyos.dto.response.VisitorResponse;
import com.societyos.entity.Flat;
import com.societyos.entity.User;
import com.societyos.entity.Visitor;
import com.societyos.entity.enums.ResidentStatus;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import com.societyos.exception.BadRequestException;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.FlatRepository;
import com.societyos.repository.ResidentRepository;
import com.societyos.repository.UserRepository;
import com.societyos.repository.VisitorRepository;
import com.societyos.security.SecurityUtils;
import com.societyos.service.NotificationService;
import com.societyos.service.VisitorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class VisitorServiceImpl implements VisitorService {

    private static final Logger log = LoggerFactory.getLogger(VisitorServiceImpl.class);
    private static final String PASS_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final VisitorRepository visitorRepository;
    private final FlatRepository flatRepository;
    private final ResidentRepository residentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public VisitorServiceImpl(VisitorRepository visitorRepository,
                              FlatRepository flatRepository,
                              ResidentRepository residentRepository,
                              UserRepository userRepository,
                              NotificationService notificationService) {
        this.visitorRepository = visitorRepository;
        this.flatRepository = flatRepository;
        this.residentRepository = residentRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public VisitorResponse preApproveVisitor(PreApproveVisitorRequest request) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        Flat flat = flatRepository.findById(request.flatId())
                .orElseThrow(() -> new ResourceNotFoundException("Flat", "id", request.flatId()));

        verifyFlatResidentOrAdmin(flat.getId(), currentUserId);

        LocalDateTime now = LocalDateTime.now();
        if (!request.validTo().isAfter(request.validFrom())) {
            throw new BadRequestException("validTo must be after validFrom");
        }
        if (!request.validTo().isAfter(now)) {
            throw new BadRequestException("validTo must be in the future");
        }

        User approver = userRepository.getReferenceById(currentUserId);
        String passCode = generateUniquePassCode("VIS");

        Visitor visitor = Visitor.builder()
                .flat(flat)
                .approvedBy(approver)
                .visitorName(request.visitorName().trim())
                .visitorPhone(request.visitorPhone().trim())
                .visitorType(request.visitorType())
                .passCode(passCode)
                .validFrom(request.validFrom())
                .validTo(request.validTo())
                .status(VisitorStatus.PRE_APPROVED)
                .remarks(request.remarks() != null ? request.remarks().trim() : null)
                .build();

        Visitor saved = visitorRepository.save(visitor);
        log.info("Pre-approved visitor id={} passCode={} for flatId={} by userId={}",
                saved.getId(), passCode, flat.getId(), currentUserId);

        return VisitorResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public VisitorResponse verifyAndCheckIn(VerifyCheckInRequest request) {
        String normalizedCode = request.passCode().trim().toUpperCase();
        Visitor visitor = visitorRepository.findByPassCode(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Visitor pass not found for code: " + normalizedCode));

        // 1. Validate flat match
        if (!visitor.getFlat().getId().equals(request.flatId())) {
            throw new BadRequestException("Visitor pass code is not valid for the specified flat");
        }

        // 2. Validate current status (reject used, rejected, pending, expired)
        VisitorStatus status = visitor.getStatus();
        if (status == VisitorStatus.CHECKED_IN || status == VisitorStatus.CHECKED_OUT) {
            throw new BadRequestException("Visitor pass has already been used (current status: " + status + ")");
        }
        if (status == VisitorStatus.REJECTED) {
            throw new BadRequestException("Visitor entry was rejected");
        }
        if (status == VisitorStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Walk-in visitor has not been approved by the resident yet");
        }
        if (status == VisitorStatus.EXPIRED) {
            throw new BadRequestException("Visitor pass has expired");
        }

        // 3. Validate entry time window
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(visitor.getValidFrom())) {
            throw new BadRequestException("Visitor pass is not valid yet (valid from " + visitor.getValidFrom() + ")");
        }
        if (now.isAfter(visitor.getValidTo())) {
            throw new BadRequestException("Visitor pass has expired (valid until " + visitor.getValidTo() + ")");
        }

        User guard = userRepository.getReferenceById(SecurityUtils.getCurrentUserId());
        visitor.setStatus(VisitorStatus.CHECKED_IN);
        visitor.setCheckInTime(now);
        visitor.setSecurityGuard(guard);
        if (request.remarks() != null && !request.remarks().isBlank()) {
            visitor.setRemarks(request.remarks().trim());
        }

        Visitor saved = visitorRepository.save(visitor);
        log.info("Visitor id={} passCode={} checked in at flatId={} by security guardId={}",
                saved.getId(), normalizedCode, visitor.getFlat().getId(), guard.getId());

        Flat flat = visitor.getFlat();
        String flatLabel = (flat.getBlock() != null ? flat.getBlock().getName() + " " : "") + flat.getFlatNumber();
        notificationService.sendVisitorArrivalNotification(
                flat.getId(), flatLabel, saved.getVisitorName(),
                saved.getVisitorType().name(), saved.getStatus(), saved.getPassCode());

        return VisitorResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public VisitorResponse checkOutVisitor(Long visitorId) {
        Visitor visitor = visitorRepository.findWithDetailsById(visitorId)
                .orElseThrow(() -> new ResourceNotFoundException("Visitor", "id", visitorId));

        if (visitor.getStatus() != VisitorStatus.CHECKED_IN) {
            throw new BadRequestException("Only CHECKED_IN visitors can be checked out (current status: " + visitor.getStatus() + ")");
        }

        visitor.setStatus(VisitorStatus.CHECKED_OUT);
        visitor.setCheckOutTime(LocalDateTime.now());
        Visitor saved = visitorRepository.save(visitor);

        log.info("Visitor id={} checked out from flatId={}", saved.getId(), visitor.getFlat().getId());
        return VisitorResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public VisitorResponse requestWalkInApproval(WalkInVisitorRequest request) {
        Flat flat = flatRepository.findById(request.flatId())
                .orElseThrow(() -> new ResourceNotFoundException("Flat", "id", request.flatId()));

        boolean hasActiveResident = residentRepository.existsByFlatIdAndStatus(flat.getId(), ResidentStatus.ACTIVE);
        if (!hasActiveResident) {
            throw new BadRequestException("Cannot request walk-in approval for a flat with no active residents");
        }

        User guard = userRepository.getReferenceById(SecurityUtils.getCurrentUserId());
        LocalDateTime now = LocalDateTime.now();
        String passCode = generateUniquePassCode("WLK");

        Visitor visitor = Visitor.builder()
                .flat(flat)
                .approvedBy(null)
                .visitorName(request.visitorName().trim())
                .visitorPhone(request.visitorPhone().trim())
                .visitorType(request.visitorType())
                .passCode(passCode)
                .validFrom(now)
                .validTo(now.plusHours(4))
                .status(VisitorStatus.PENDING_APPROVAL)
                .securityGuard(guard)
                .remarks(request.remarks() != null ? request.remarks().trim() : null)
                .build();

        Visitor saved = visitorRepository.save(visitor);
        log.info("Logged walk-in visitor id={} for flatId={} awaiting resident approval (guardId={})",
                saved.getId(), flat.getId(), guard.getId());

        String flatLabel = (flat.getBlock() != null ? flat.getBlock().getName() + " " : "") + flat.getFlatNumber();
        notificationService.sendVisitorArrivalNotification(
                flat.getId(), flatLabel, saved.getVisitorName(),
                saved.getVisitorType().name(), saved.getStatus(), saved.getPassCode());

        return VisitorResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public VisitorResponse decideWalkInVisitor(Long visitorId, VisitorDecisionRequest request) {
        Visitor visitor = visitorRepository.findWithDetailsById(visitorId)
                .orElseThrow(() -> new ResourceNotFoundException("Visitor", "id", visitorId));

        Long currentUserId = SecurityUtils.getCurrentUserId();
        verifyFlatResidentOrAdmin(visitor.getFlat().getId(), currentUserId);

        if (visitor.getStatus() != VisitorStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only PENDING_APPROVAL walk-in requests can be approved or rejected");
        }

        User approver = userRepository.getReferenceById(currentUserId);
        visitor.setApprovedBy(approver);

        if (request.approved()) {
            LocalDateTime now = LocalDateTime.now();
            int validHours = request.validHours() != null ? request.validHours() : 4;
            visitor.setStatus(VisitorStatus.PRE_APPROVED);
            visitor.setValidFrom(now);
            visitor.setValidTo(now.plusHours(validHours));
        } else {
            visitor.setStatus(VisitorStatus.REJECTED);
        }

        if (request.remarks() != null && !request.remarks().isBlank()) {
            visitor.setRemarks(request.remarks().trim());
        }

        Visitor saved = visitorRepository.save(visitor);
        log.info("Walk-in visitor id={} decision={} by userId={}",
                saved.getId(), saved.getStatus(), currentUserId);

        return VisitorResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public VisitorResponse getVisitorById(Long visitorId) {
        Visitor visitor = visitorRepository.findWithDetailsById(visitorId)
                .orElseThrow(() -> new ResourceNotFoundException("Visitor", "id", visitorId));

        if (!SecurityUtils.hasRole("ROLE_ADMIN") && !SecurityUtils.hasRole("ROLE_SECURITY")) {
            verifyFlatResidentOrAdmin(visitor.getFlat().getId(), SecurityUtils.getCurrentUserId());
        }

        return VisitorResponse.fromEntity(visitor);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VisitorResponse> getVisitorLog(Long flatId, VisitorStatus status, VisitorType visitorType,
                                               LocalDateTime fromTime, LocalDateTime toTime, Pageable pageable) {
        return visitorRepository.searchVisitors(flatId, status, visitorType, fromTime, toTime, pageable)
                .map(VisitorResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VisitorResponse> getMyVisitors(Pageable pageable) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        List<Long> myFlatIds = residentRepository.findByUserIdAndStatus(currentUserId, ResidentStatus.ACTIVE)
                .stream()
                .map(r -> r.getFlat().getId())
                .distinct()
                .toList();

        if (myFlatIds.isEmpty()) {
            return Page.empty(pageable);
        }

        return visitorRepository.findByFlatIdIn(myFlatIds, pageable)
                .map(VisitorResponse::fromEntity);
    }

    private String generateUniquePassCode(String prefix) {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(prefix).append('-');
            for (int i = 0; i < 6; i++) {
                sb.append(PASS_CODE_CHARS.charAt(SECURE_RANDOM.nextInt(PASS_CODE_CHARS.length())));
            }
            String candidate = sb.toString();
            if (!visitorRepository.existsByPassCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique visitor pass code");
    }

    private void verifyFlatResidentOrAdmin(Long flatId, Long userId) {
        if (SecurityUtils.hasRole("ROLE_ADMIN")) {
            return;
        }
        boolean isActiveResident = residentRepository.findByFlatIdAndStatus(flatId, ResidentStatus.ACTIVE)
                .stream()
                .anyMatch(r -> r.getUser().getId().equals(userId));

        if (!isActiveResident) {
            throw new AccessDeniedException("You do not have permission to manage visitors for this flat");
        }
    }
}
