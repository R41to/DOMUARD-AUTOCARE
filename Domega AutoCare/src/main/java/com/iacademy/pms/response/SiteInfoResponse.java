package com.iacademy.pms.response;

/** Shop details shown on the public website. Values come from .env / environment variables. */
public record SiteInfoResponse(String name, String address, String hours, String phone) {}
