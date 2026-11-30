package ips103.app.service.receipt.impl.command;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ips103.app.domain.entity.Member;
import ips103.app.domain.entity.Receipt;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.domain.value.Charge;
import ips103.app.domain.value.CourseCharge;
import ips103.app.domain.value.Period;
import ips103.app.persistence.UnitOfWork;
import ips103.app.service.Command;
import ips103.app.service.auth.guard.RequiresPermission;
import ips103.app.service.auth.permission.Permission;
import ips103.app.service.exceptions.BusinessException;
import ips103.app.service.receipt.ChargeSource;
import ips103.app.service.utils.BusinessChecks;

/**
 * Command that generates the receipts of a period from its charges. It checks
 * every charge before saving any receipt, so a bad charge generates none.
 */
@RequiresPermission(Permission.MANAGE_RECEIPTS)
public final class GenerateReceipts implements Command<List<Receipt>> {
    private final Period period;
    private final LocalDate issueDate;
    private final ChargeSource source;

    /**
     * Creates the command.
     *
     * @param period    period the receipts belong to.
     * @param issueDate day the receipts are issued.
     * @param source    where the charges come from.
     */
    public GenerateReceipts(Period period, LocalDate issueDate, ChargeSource source) {
        assert period != null : "the period cannot be null";
        assert issueDate != null : "the issue date cannot be null";
        assert source != null : "the charge source cannot be null";
        this.period = period;
        this.issueDate = issueDate;
        this.source = source;
    }

    /**
     * Generates the receipts that the period does not have yet.
     *
     * @param work operations available during the command.
     * @return the receipts generated now.
     * @throws BusinessException if a charge is not valid.
     */
    @Override
    public List<Receipt> execute(UnitOfWork work) throws BusinessException {
        List<Charge> charges = source.chargesFor(work, period);

        ValidationResult validation = ValidationResult.valid();
        List<Member> members = new ArrayList<>();
        for (int index = 0; index < charges.size(); index++) {
            Charge charge = charges.get(index);
            String property = "charges[" + index + "]";
            Optional<Member> member = charge.memberId() > 0 ? work.forMembers().findById(charge.memberId())
                    : Optional.empty();
            if (member.isEmpty())
                validation.add(property, "receipt.charge.member");
            if (charge.courses().isEmpty() || charge.courses().stream().anyMatch(GenerateReceipts::noCourse))
                validation.add(property, "receipt.charge.courses");
            if (charge.courses().stream().anyMatch(course -> course.amountCents() <= 0))
                validation.add(property, "receipt.charge.amount");
            if (charge.description() == null || charge.description().isBlank()
                    || charge.description().length() > Receipt.MAX_DESCRIPTION_LENGTH)
                validation.add(property, "receipt.charge.description");
            members.add(member.orElse(null));
        }
        BusinessChecks.check(validation);

        List<Receipt> generated = new ArrayList<>();
        for (int index = 0; index < charges.size(); index++) {
            Charge charge = charges.get(index);
            if (work.forReceipts().exists(charge.memberId(), period))
                continue;
            Member member = members.get(index);
            Receipt receipt = new Receipt(0, 0, member.getId(), member.getName() + " " + member.getSurname(),
                    member.getNif(), charge.courseNames(), charge.totalCents(), issueDate, period.start(), period.end(),
                    charge.description());
            generated.add(work.forReceipts().save(receipt));
        }
        return generated;
    }

    private static boolean noCourse(CourseCharge course) {
        return course.course() == null || course.course().isBlank();
    }
}