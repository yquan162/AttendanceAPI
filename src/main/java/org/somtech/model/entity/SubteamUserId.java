package org.somtech.model.entity;

import jakarta.persistence.Embeddable;
import lombok.*;
import java.io.Serializable;

@Embeddable
@Getter
@Setter // Explicitly add setters
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class SubteamUserId implements Serializable {
    private Long subteamId;
    private Long userId;
}