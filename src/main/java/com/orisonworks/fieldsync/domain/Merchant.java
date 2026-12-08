package com.orisonworks.fieldsync.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "merchants")
public class Merchant {
    @Id
    public String id;
    public String name;
    public String district;
    public String phone;
}
