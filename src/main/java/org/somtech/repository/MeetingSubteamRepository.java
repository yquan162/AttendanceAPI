package org.somtech.repository;

import org.somtech.model.entity.MeetingSubteam;
import org.somtech.model.entity.MeetingSubteamId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MeetingSubteamRepository extends JpaRepository<MeetingSubteam, MeetingSubteamId> {

    List<MeetingSubteam> findByMeetingId(Long meetingId);

    List<MeetingSubteam> findBySubteamId(Long subteamId);

    @Query("SELECT ms FROM MeetingSubteam ms WHERE ms.subteam.id IN :subteamIds")
    List<MeetingSubteam> findBySubteamIds(@Param("subteamIds") List<Long> subteamIds);

    void deleteByMeetingId(Long meetingId);
}