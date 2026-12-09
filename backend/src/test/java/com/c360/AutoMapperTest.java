package com.c360;

import static com.c360.FakeCrm.f;
import static com.c360.FakeCrm.lookup;
import static com.c360.FakeCrm.pick;
import static org.assertj.core.api.Assertions.assertThat;

import com.c360.setup.AutoMapper;
import com.c360.setup.SchemaScanner;
import org.junit.jupiter.api.Test;

class AutoMapperTest {
    private final AutoMapper mapper = new AutoMapper();

    @Test
    void detectsBankingFromAccountAndLoanFields() {
        var crm = FakeCrm.withBasics()
                .module("Loan_Accounts", "Loan Accounts", f("Name", "Loan Name", "text"),
                        f("Account_Number", "Account Number", "text"), f("Sanctioned", "Sanctioned Amount", "currency"),
                        f("Outstanding", "Outstanding Amount", "currency"),
                        f("EMI", "EMI", "currency"), f("IFSC", "IFSC Code", "text"), f("Interest_Rate", "Interest Rate", "double"),
                        pick("Loan_Status", "Loan Status", "Active", "Closed"), pick("Loan_Type", "Loan Type", "Home Loan", "Personal Loan"),
                        lookup("Borrower", "Borrower", "Contacts"))
                .relatedList("Contacts", "Loan_Accounts", "Loans");

        var pack = mapper.propose("org1", new SchemaScanner(crm).scan());

        assertThat(pack.domain()).isEqualTo("banking");
        assertThat(pack.customer().module()).isEqualTo("Contacts");
        assertThat(pack.holdings()).singleElement().satisfies(h -> {
            assertThat(h.module()).isEqualTo("Loan_Accounts");
            assertThat(h.relatedList()).isEqualTo("Loans");
            assertThat(h.valueField()).isEqualTo("Outstanding");
            assertThat(h.statusField()).isEqualTo("Loan_Status");
            assertThat(h.typeField()).isEqualTo("Loan_Type");
            assertThat(h.refField()).isEqualTo("Account_Number");
        });
        assertThat(pack.maskedFields()).contains("Loan_Accounts.Account_Number", "Contacts.Phone", "Contacts.Email");
        assertThat(pack.timeline()).extracting("channel").containsExactly("CALL", "CASE");
        assertThat(pack.layout()).extractingByKey("labels").asString().contains("Accounts & Loans");
    }

    @Test
    void detectsInsuranceFromPolicyAndClaimFields() {
        var crm = FakeCrm.withBasics()
                .module("Policies", "Policies", f("Policy_Name", "Policy Name", "text"), f("Policy_Number", "Policy Number", "text"),
                        f("Premium", "Premium", "currency"), f("Sum_Assured", "Sum Assured", "currency"),
                        pick("Policy_Status", "Policy Status", "In force", "Lapsed"), f("Nominee", "Nominee", "text"),
                        lookup("Policyholder", "Policyholder", "Contacts"))
                .module("Claims", "Claims", f("Name", "Claim Name", "text"), pick("Claim_Status", "Claim Status", "Filed", "Settled"));

        var pack = mapper.propose("org2", new SchemaScanner(crm).scan());

        assertThat(pack.domain()).isEqualTo("insurance");
        assertThat(pack.holdings()).singleElement().satisfies(h -> {
            assertThat(h.module()).isEqualTo("Policies");
            assertThat(h.valueField()).isEqualTo("Premium");
            assertThat(h.refField()).isEqualTo("Policy_Number");
        });
        assertThat(pack.maskedFields()).contains("Policies.Policy_Number");
        assertThat(pack.evidence()).anyMatch(e -> e.contains("policy") && e.contains("premium"));
    }

    @Test
    void fallsBackToGenericWhenNoDomainWords() {
        var crm = FakeCrm.withBasics()
                .module("Deals", "Deals", f("Deal_Name", "Deal Name", "text"), f("Amount", "Amount", "currency"),
                        pick("Stage", "Stage", "Qualification", "Closed Won"), lookup("Contact_Name", "Contact Name", "Contacts"));
        var pack = mapper.propose("org3", new SchemaScanner(crm).scan());
        assertThat(pack.domain()).isEqualTo("generic");
        assertThat(pack.holdings()).extracting("module").containsExactly("Deals");
        assertThat(pack.layout()).extractingByKey("labels").asString().contains("holdings=Deals");
    }

    @Test
    void picksSubjectAndGrandTotalForInvoiceLikeModules() {
        var crm = FakeCrm.withBasics()
                .module("Invoices", "Invoices",
                        f("Billing_Flat_House_No_Building_Apartment_Name", "Billing Flat/House No/Building/Apartment Name", "text"),
                        f("Excise_Duty", "Excise Duty", "currency"), f("Discount", "Discount", "currency"),
                        f("Subject", "Subject", "text"), f("Sub_Total", "Sub Total", "currency"),
                        f("Grand_Total", "Grand Total", "currency"), pick("Status", "Status", "Created", "Paid"),
                        lookup("Contact_Name", "Contact Name", "Contacts"));
        var pack = mapper.propose("org4", new SchemaScanner(crm).scan());
        assertThat(pack.holdings()).singleElement().satisfies(h -> {
            assertThat(h.nameField()).isEqualTo("Subject");
            assertThat(h.valueField()).isEqualTo("Grand_Total");
            assertThat(h.statusField()).isEqualTo("Status");
        });
    }

    @Test
    void skipsSystemModules() {
        var schema = new SchemaScanner(FakeCrm.withBasics()).scan();
        assertThat(schema.modules()).extracting("apiName").doesNotContain("Reports");
    }
}
