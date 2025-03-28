package org.somtech.model.entity;

import jakarta.persistence.*;
import jakarta.persistence.MapsId;
import lombok.*; // Keep relevant imports

// Replace @Data with specific annotations
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id") // <--- Crucial change: Base on composite ID only
@ToString(exclude = {"subteam", "user"}) // Optional but recommended
@Entity
@Table(name = "subteam_member")
public class SubteamMember {

    @EmbeddedId
    private SubteamUserId id = new SubteamUserId();

    // Exclusions are handled by @EqualsAndHashCode(of = "id") and @ToString(exclude=...)
    @ManyToOne(fetch = FetchType.LAZY) // Consider LAZY fetch here too
    @MapsId("subteamId")
    @JoinColumn(name = "subteam_id")
    private Subteam subteam;

    @ManyToOne(fetch = FetchType.LAZY) // Consider LAZY fetch here too
    @MapsId("userId")
    @JoinColumn(name = "user_id")
    private User user;

}