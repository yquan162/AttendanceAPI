package org.somtech.security;

import org.somtech.model.entity.Subteam;
import org.somtech.model.entity.SubteamCoLead;
import org.somtech.model.entity.SubteamMember;
import org.somtech.model.entity.User;
import org.somtech.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
        Subteam subteam = new Subteam();
        subteam.setName(name);
        subteam.setDescription(description);
        return subteamRepository.save(subteam);
    }

    @Transactional
    public void assignLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        subteam.setLead(user);
        if (!subteamRepository.findByLeadId(userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a lead of this subteam");
        }
        subteamRepository.save(subteam);
    }

    @Transactional
    public void addCoLead(Long subteamId, Long userId) {
        Subteam subteam = subteamRepository.findById(subteamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subteam not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (subteamCoLeadRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a co-lead of this subteam");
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

        if (subteamMemberRepository.existsBySubteamIdAndUserId(subteamId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a member of this subteam");
        }

        SubteamMember member = new SubteamMember();
        member.setSubteam(subteam);
        member.setUser(user);
        subteamMemberRepository.save(member);
    }

}