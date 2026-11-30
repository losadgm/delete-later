package ips103.app.service.pass.impl;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import ips103.app.domain.entity.Facility;
import ips103.app.domain.value.PassCart;
import ips103.app.domain.value.PassPaymentMethod;
import ips103.app.domain.value.PassQuote;
import ips103.app.service.CommandExecutor;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.pass.PassService;
import ips103.app.service.pass.impl.command.ListMyPasses;
import ips103.app.service.pass.impl.command.ListPassFacilities;
import ips103.app.service.pass.impl.command.PurchasePasses;
import ips103.app.service.pass.impl.command.QuotePassPurchase;

/** Delegates each operation to one authorized transaction. */
public final class PassServiceImpl implements PassService {
    private final CommandExecutor commands;
    private final Clock clock;

    public PassServiceImpl(CommandExecutor commands, Clock clock) {
        this.commands = Objects.requireNonNull(commands);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<Facility> listFacilities() throws BusinessException {
        return commands.execute(new ListPassFacilities());
    }

    @Override
    public PassQuote quote(long memberId, long facilityId, PassCart cart) throws BusinessException {
        return commands.execute(new QuotePassPurchase(memberId, facilityId, cart));
    }

    @Override
    public PurchaseResult purchase(long memberId, long facilityId, PassCart cart, PassPaymentMethod method,
            int expectedTotalCents, String requestToken) throws BusinessException {
        return commands.execute(new PurchasePasses(memberId, facilityId, cart, method, expectedTotalCents, requestToken, clock));
    }

    @Override
    public PassHistory myPasses(long memberId) throws BusinessException {
        return commands.execute(new ListMyPasses(memberId));
    }
}
