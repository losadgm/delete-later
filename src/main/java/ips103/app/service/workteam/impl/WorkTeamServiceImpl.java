package ips103.app.service.workteam.impl;

import java.util.List;

import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.workteam.WorkTeamService;
import ips103.app.service.workteam.impl.command.CreateWorkTeam;

public final class WorkTeamServiceImpl implements WorkTeamService {
    private final CommandExecutor commands;

    public WorkTeamServiceImpl(CommandExecutor commands) {
        this.commands = commands;
    }

    @Override
    public CreatedWorkTeam create(List<Long> employeeIds, List<Long> facilityIds) throws BusinessException {
        return commands.execute(new CreateWorkTeam(employeeIds, facilityIds));
    }
}
