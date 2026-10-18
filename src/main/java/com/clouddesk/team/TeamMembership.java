package com.clouddesk.team;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.clouddesk.organization.OrganizationMembership;

@Entity
@Table(
        name = "team_memberships",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_team_membership",
                columnNames = {"team_id", "organization_membership_id"}))
public class TeamMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_membership_id", nullable = false)
    private OrganizationMembership organizationMembership;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected TeamMembership() {
    }

    public TeamMembership(
            Team team,
            OrganizationMembership organizationMembership,
            Instant joinedAt) {
        this.team = team;
        this.organizationMembership = organizationMembership;
        this.joinedAt = joinedAt;
    }

    public Long getId() {
        return id;
    }

    public Team getTeam() {
        return team;
    }

    public OrganizationMembership getOrganizationMembership() {
        return organizationMembership;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
