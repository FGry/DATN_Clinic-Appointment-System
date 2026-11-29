package fsa.grp4.clinic_appointment.entity;

import java.math.BigDecimal;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "doctors",
        indexes = @Index(name = "idx_doctors_specialty_id", columnList = "specialty_id")
)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Doctor extends BaseEntity {

    @Id
    @GeneratedValue(strategy = jakarta.persistence.GenerationType.IDENTITY)
    int id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    Specialty specialty;

    @Builder.Default
    @Column(nullable = false, precision = 10, scale = 2)
    BigDecimal fee = BigDecimal.ZERO;

    @Column(columnDefinition = "text")
    String experience;

    @Column(name = "ava_url", columnDefinition = "text")
    String avaUrl;

    @Builder.Default
    @jakarta.persistence.OneToMany(mappedBy = "doctor", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    java.util.List<DoctorSchedule> schedules = new java.util.ArrayList<>();
}
