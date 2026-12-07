package com.societyos.service;

import com.societyos.entity.Complaint;

import java.util.List;

public interface NotificationService {
    void sendSlaBreachAlert(List<Complaint> breachedComplaints);
}
