package com.societyos.service;

import com.societyos.dto.request.PreApproveVisitorRequest;
import com.societyos.dto.request.VerifyCheckInRequest;
import com.societyos.dto.request.VisitorDecisionRequest;
import com.societyos.dto.request.WalkInVisitorRequest;
import com.societyos.dto.response.VisitorResponse;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface VisitorService {
    VisitorResponse preApproveVisitor(PreApproveVisitorRequest request);
    VisitorResponse verifyAndCheckIn(VerifyCheckInRequest request);
    VisitorResponse checkOutVisitor(Long visitorId);
    VisitorResponse requestWalkInApproval(WalkInVisitorRequest request);
    VisitorResponse decideWalkInVisitor(Long visitorId, VisitorDecisionRequest request);
    VisitorResponse getVisitorById(Long visitorId);
    Page<VisitorResponse> getVisitorLog(Long flatId, VisitorStatus status, VisitorType visitorType,
                                        LocalDateTime fromTime, LocalDateTime toTime, Pageable pageable);
    Page<VisitorResponse> getMyVisitors(Pageable pageable);
}
