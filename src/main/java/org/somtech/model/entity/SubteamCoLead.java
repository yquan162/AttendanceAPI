package org.somtech.model.entity;

import jakarta.persistence.*;
import jakarta.persistence.MapsId;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "subteam_co_lead")
public class SubteamCoLead {
    @EmbeddedId
    private SubteamUserId id = new SubteamUserId();;

    @ManyToOne
    @MapsId("subteamId")
    @JoinColumn(name = "subteam_id")
    private Subteam subteam;

    @ManyToOne
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}