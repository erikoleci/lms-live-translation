package com.tili.livetranslation.domain;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.*;
import java.time.Instant;

/** Key/value row backing the admin configuration screen (spec 12). */
@Entity
@Table(name = "admin_setting")
public class AdminSetting extends PanacheEntityBase {

    @Id
    @Column(name = "setting_key")
    public String key;

    @Column(name = "setting_value", nullable = false, columnDefinition = "TEXT")
    public String value;

    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt = Instant.now();
}
