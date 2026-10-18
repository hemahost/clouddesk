package com.clouddesk.team;

import org.springframework.stereotype.Component;

@Component
public class TeamAccessService {

    private final TeamRepository teamRepository;

    public TeamAccessService(TeamRepository teamRepository) {
        this.teamRepository = teamRepository;
    }

    public Team requireTeam(Long organizationId, Long teamId) {
        return teamRepository.findByIdAndOrganization_Id(teamId, organizationId)
                .orElseThrow(TeamNotFoundException::new);
    }
}
