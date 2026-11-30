package ips103.app.service.receipt.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import ips103.app.domain.entity.Receipt;

/**
 * Writes the receipts as a SEPA direct debit file (pain.008), the format the
 * banks take to collect them, in the name of the club. It is a simple version:
 * the application keeps no bank accounts, so the account of the club and the one
 * of every member are the fixed values below, until the real ones are stored.
 */
public final class SepaDirectDebit {
    private static final String CREDITOR_IBAN = "ES0000000000000000000000";
    private static final String DEBTOR_IBAN = "ES0000000000000000000000";
    private static final int COLLECTION_DELAY_DAYS = 5;
    private static final int MAX_NAME_LENGTH = 70;
    private static final int MAX_REMITTANCE_LENGTH = 140;
    private static final DateTimeFormatter ID_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private static final String HEADER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pain.008.001.02">
              <CstmrDrctDbtInitn>
                <GrpHdr>
                  <MsgId>%1$s</MsgId>
                  <CreDtTm>%2$s</CreDtTm>
                  <NbOfTxs>%3$s</NbOfTxs>
                  <CtrlSum>%4$s</CtrlSum>
                  <InitgPty><Nm>%5$s</Nm></InitgPty>
                </GrpHdr>
                <PmtInf>
                  <PmtInfId>%1$s</PmtInfId>
                  <PmtMtd>DD</PmtMtd>
                  <NbOfTxs>%3$s</NbOfTxs>
                  <CtrlSum>%4$s</CtrlSum>
                  <PmtTpInf>
                    <SvcLvl><Cd>SEPA</Cd></SvcLvl>
                    <LclInstrm><Cd>CORE</Cd></LclInstrm>
                    <SeqTp>RCUR</SeqTp>
                  </PmtTpInf>
                  <ReqdColltnDt>%6$s</ReqdColltnDt>
                  <Cdtr><Nm>%5$s</Nm></Cdtr>
                  <CdtrAcct><Id><IBAN>%7$s</IBAN></Id></CdtrAcct>
                  <CdtrAgt><FinInstnId><Othr><Id>NOTPROVIDED</Id></Othr></FinInstnId></CdtrAgt>
                  <ChrgBr>SLEV</ChrgBr>
            """;

    private static final String TRANSACTION = """
                  <DrctDbtTxInf>
                    <PmtId><EndToEndId>RECEIPT-%1$s</EndToEndId></PmtId>
                    <InstdAmt Ccy="EUR">%2$s</InstdAmt>
                    <DrctDbtTx><MndtRltdInf><MndtId>MEMBER-%3$s</MndtId><DtOfSgntr>%4$s</DtOfSgntr></MndtRltdInf></DrctDbtTx>
                    <DbtrAgt><FinInstnId><Othr><Id>NOTPROVIDED</Id></Othr></FinInstnId></DbtrAgt>
                    <Dbtr><Nm>%5$s</Nm></Dbtr>
                    <DbtrAcct><Id><IBAN>%6$s</IBAN></Id></DbtrAcct>
                    <RmtInf><Ustrd>%7$s</Ustrd></RmtInf>
                  </DrctDbtTxInf>
            """;

    private static final String FOOTER = """
                </PmtInf>
              </CstmrDrctDbtInitn>
            </Document>
            """;

    private SepaDirectDebit() {
    }

    /**
     * Writes the receipts as a direct debit file.
     *
     * @param receipts  receipts to collect.
     * @param creditor  name of the club, who collects them.
     * @param createdAt moment the file is made.
     * @return the content of the file, in XML.
     */
    public static String write(List<Receipt> receipts, String creditor, LocalDateTime createdAt) {
        assert receipts != null : "the receipts cannot be null";
        assert creditor != null && !creditor.isBlank() : "the creditor cannot be blank";
        assert createdAt != null : "the moment cannot be null";

        long total = receipts.stream().mapToLong(Receipt::getAmountCents).sum();
        String id = "RECEIPTS-" + createdAt.format(ID_FORMAT);
        StringBuilder xml = new StringBuilder(HEADER.formatted(id, createdAt.format(TIME_FORMAT), receipts.size(),
                amount(total), escape(cut(creditor, MAX_NAME_LENGTH)), createdAt.toLocalDate().plusDays(COLLECTION_DELAY_DAYS),
                CREDITOR_IBAN));
        for (Receipt receipt : receipts) {
            String remittance = receipt.getDescription() + ": " + receipt.getCourseFee();
            xml.append(TRANSACTION.formatted(receipt.getId(), amount(receipt.getAmountCents()),
                    receipt.getMemberId(), receipt.getPeriodStart(),
                    escape(cut(receipt.getMemberName(), MAX_NAME_LENGTH)), DEBTOR_IBAN,
                    escape(cut(remittance, MAX_REMITTANCE_LENGTH))));
        }
        return xml.append(FOOTER).toString();
    }

    private static String amount(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString();
    }

    private static String cut(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}