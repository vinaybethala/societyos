package com.societyos.service;

import com.societyos.dto.request.AssignComplaintRequest;
import com.societyos.dto.request.CreateComplaintRequest;
import com.societyos.dto.request.RateComplaintRequest;
import com.societyos.dto.request.UpdateComplaintStatusRequest;
import com.societyos.dto.response.ComplaintHistoryResponse;
import com.societyos.dto.response.ComplaintResponse;
import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import com.societyos.entity.enums.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface ComplaintService {
    ComplaintResponse createComplaint(CreateComplaintRequest request);
    ComplaintResponse assignVendor(Long complaintId, AssignComplaintRequest request);
    ComplaintResponse updateStatus(Long complaintId, UpdateComplaintStatusRequest request);
    ComplaintResponse rateResolution(Long complaintId, RateComplaintRequest request);
    ComplaintResponse getComplaintById(Long complaintId);
    List<ComplaintHistoryResponse> getComplaintHistory(Long complaintId);
    Page<ComplaintResponse> getAllComplaints(ComplaintStatus status, ComplaintPriority priority,
                                             ComplaintCategory category, Long flatId, Pageable pageable);
    Page<ComplaintResponse> getMyComplaints(Pageable pageable);
    int escalateBreachedSlas(LocalDateTime asOf);
}
