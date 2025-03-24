package org.somtech.security.service;

import org.somtech.model.entity.*;
import org.somtech.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class SubteamService {
    private final SubteamRepository subteamRepository;
    private final UserRepository userRepository;
    private final SubteamCoLeadRepository subteamCoLeadRepository;
    private final SubteamMemberRepository subteamMemberRepository;

    @Autowired
    public SubteamService(
            SubteamRepository subteamRepository,
            UserRepository userRepository,
            SubteamCoLeadRepository subteamCoLeadRepository,
            SubteamMemberRepository subteamMemberRepository) {
        this.subteamRepository = subteamRepository;
        this.userRepository = userRepository;
        this.subteamCoLeadRepository = subteamCoLeadRepository;
        this.subteamMemberRepository = subteamMemberRepository;
    }

    @Transactional
    public Subteam createSubteam(String name, String description) {
        // Check if a subteam with the same name already exists
        if (subteamRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A subteam with the name '" + name + "' already exists"
            );
        }

        Subteam subteam = new Subteam();
        subteam.setName(name);
        subteam.setDescription(description);
        subteam.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return subteamRepository.save(subteam);
    }

    private void validateNoExistingRoles(Long subteamId, Long userId, String attemptedRole) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));

        // Check if user is lead
        if (subteam.getLead() != null && subteam.getLead().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a lead and cannot be " + attemptedRole);
        }

        // Check if user is co-lead
        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead and cannot be " + attemptedRole);
        }

        // Check if user is member
        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member and cannot be " + attemptedRole);
        }
    }

    @Transactional
    public void assignLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user has any other roles in this subteam
        validateNoExistingRoles(subteamId, userId, "lead");

        // Check if user is already a lead of any OTHER subteam
        List<Subteam> leadingSubteams = subteamRepository.findByLeadId(userId);
        boolean isLeadingOtherSubteam = leadingSubteams.stream()
                .anyMatch(s -> !s.getId().equals(subteamId));

        if (isLeadingOtherSubteam) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a lead of another subteam");
        }

        subteam.setLead(user);
        subteamRepository.save(subteam);
    }

    @Transactional
    public void addCoLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user has any other roles in this subteam
        validateNoExistingRoles(subteamId, userId, "co-lead");

        // Check if user is a co-lead in any other subteam
        List<SubteamCoLead> otherCoLeadRoles = subteamCoLeadRepository.findByUserId(userId);
        boolean isCoLeadElsewhere = otherCoLeadRoles.stream()
                .anyMatch(cl -> !cl.getSubteam().getId().equals(subteamId));

        if (isCoLeadElsewhere) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a co-lead of another subteam");
        }

        SubteamCoLead coLead = new SubteamCoLead();
        coLead.setSubteam(subteam);
        coLead.setUser(user);
        subteamCoLeadRepository.save(coLead);
    }

    @Transactional
    public void addMember(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        // Check if user has any other roles in this subteam
        validateNoExistingRoles(subteamId, userId, "member");

        // Check if user is a member in any other subteam
        List<SubteamMember> otherMemberRoles = subteamMemberRepository.findByUserId(userId);
        boolean isMemberElsewhere = otherMemberRoles.stream()
                .anyMatch(m -> !m.getSubteam().getId().equals(subteamId));

        if (isMemberElsewhere) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "User is already a member of another subteam");
        }

        SubteamMember member = new SubteamMember();
        member.setSubteam(subteam);
        member.setUser(user);
        subteamMemberRepository.save(member);
    }

    @Transactional
    public void removeLead(Long subteamId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        subteam.setLead(null);
        subteamRepository.save(subteam);
    }

    @Transactional
    public void removeCoLead(Long subteamId, Long userId) {
        if (!subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User is not a co-lead of this subteam");
        }
        SubteamUserId id = new SubteamUserId(subteamId, userId);
        subteamCoLeadRepository.deleteById(id);
    }

    @Transactional
    public void removeMember(Long subteamId, Long userId) {
        if (!subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User is not a member of this subteam");
        }
        SubteamUserId id = new SubteamUserId(subteamId, userId);
        subteamMemberRepository.deleteById(id);
    }

}