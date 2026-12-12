package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Invitation;

import java.time.Instant;

public record InvitationContext(String token, Invitation invitation, Instant now) {
}
