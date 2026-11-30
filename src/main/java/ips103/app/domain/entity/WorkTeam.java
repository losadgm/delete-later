package ips103.app.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

/** A work team: the employees who look after some facilities, under a generated name. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkTeam {
    private long id;
    private int version;
    @NonNull
    private String name;
}
