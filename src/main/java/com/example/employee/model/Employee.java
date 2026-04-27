package com.example.employee.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@Document(collection = "employees")
@CompoundIndexes({
    @CompoundIndex(name = "dept_active_idx", def = "{'department': 1, 'active': 1}"),
    @CompoundIndex(name = "name_idx",        def = "{'lastName': 1, 'firstName': 1}")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Employee {

    @Id
    private String id;

    @Indexed(unique = true)
    private String employeeId;

    private String firstName;
    private String lastName;

    @Indexed(unique = true)
    private String email;

    private Department department;
    private String role;
    private BigDecimal salary;
    private LocalDate startDate;

    /* Using `active` as the field name; @JsonProperty maps it to `isActive` in JSON. */
    @JsonProperty("isActive")
    @Builder.Default
    private boolean active = true;

    private String managerId;
    private Location location;

    @Builder.Default
    private Map<String, String> metadata = new HashMap<>();

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    @Version
    private Long version;
}
