package com.orisonworks.fieldsync.web.dto;

/** DUPLICATE means the server already has this record; the device can safely clear it from its outbox. */
public enum ItemStatus { ACCEPTED, DUPLICATE, REJECTED }
