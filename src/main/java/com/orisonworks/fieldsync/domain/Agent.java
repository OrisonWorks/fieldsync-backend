package com.orisonworks.fieldsync.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "agents")
public class Agent {
    @Id
    public String id;
    public String name;
    public String region;
    public String apiKey;
    public boolean active;
}
