package org.somtech.model.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "meeting_subteam")
@Data
@NoArgsConstructor
public class MeetingSubteam {
    @EmbeddedId
    private MeetingSubteamId id = new MeetingSubteamId();

    @ManyToOne
    @MapsId("meetingId")
    @JoinColumn(name = "meeting_id")
    private Meeting meeting;

    @ManyToOne
    @MapsId("subteamId")
    @JoinColumn(name = "subteam_id")
    private Subteam subteam;
}