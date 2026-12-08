package com.orisonworks.fieldsync.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "kyc_records")
public class KycRecord {
    @Id
    public UUID clientRecordId;
    public String agentId;
    public String deviceId;
    public Instant capturedAt;
    public Instant receivedAt;
    public String fullName;
    public String nrcNumber;
    public String phone;
    public LocalDate dateOfBirth;
    public String address;
    public Double gpsLat;
    public Double gpsLng;
    public String idPhotoRef;
    @Enumerated(EnumType.STRING)
    public KycStatus status;
    public String proofHash;
}
