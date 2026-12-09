package com.c360;

import static com.c360.FakeCrm.f;
import static com.c360.FakeCrm.lookup;
import static com.c360.FakeCrm.pick;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.c360.config.C360Properties;
import com.c360.engine.Customer360Engine;
import com.c360.engine.SetupRequiredException;
import com.c360.pack.InMemoryPackStore;
import com.c360.setup.AutoMapper;
import com.c360.setup.SchemaScanner;
import com.c360.setup.SetupService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EngineTest {

    private FakeCrm insuranceOrg() {
        var crm = FakeCrm.withBasics()
                .module("Policies", "Policies", f("Policy_Name", "Policy Name", "text"), f("Policy_Number", "Policy Number", "text"),
                        f("Premium", "Premium", "currency"), pick("Policy_Status", "Policy Status", "In force"),
                        f("Nominee", "Nominee", "text"), lookup("Policyholder", "Policyholder", "Contacts"))
                .module("Claims", "Claims", f("Name", "Claim Name", "text"), pick("Claim_Status", "Claim Status", "Filed"))
                .relatedList("Contacts", "Policies", "Policies");
        crm.records.put("Contacts/C1", Map.of("Full_Name", "Asha Rao", "Email", "asha@example.com", "Phone", "9876543210",
                "Account_Name", Map.of("id", "A1", "name", "Rao Traders")));
        crm.related.put("Contacts/C1/Policies", List.of(Map.of("id", "P1", "Policy_Name", "Term Life", "Policy_Number", "TL00012345",
                "Premium", 18000, "Policy_Status", "In force")));
        crm.related.put("Contacts/C1/Calls", List.of(Map.of("Subject", "Renewal reminder", "Call_Start_Time", "2026-12-01T10:00:00+05:30", "Call_Type", "Outbound")));
        crm.related.put("Contacts/C1/Cases", List.of(Map.of("Subject", "Claim query", "Created_Time", "2026-12-03T09:00:00+05:30", "Status", "New")));
        return crm;
    }

    @Test
    void buildsMaskedCustomer360FromApprovedPack() {
        var crm = insuranceOrg();
        var store = new InMemoryPackStore();
        var setup = new SetupService(new SchemaScanner(crm), new AutoMapper(), store);
        var engine = new Customer360Engine(store, crm, new C360Properties(List.of("*"), "generic", 3));

        setup.scan("org9");
        assertThatThrownBy(() -> engine.build("org9", "C1")).isInstanceOf(SetupRequiredException.class);

        setup.approve("org9", null);
        var c360 = engine.build("org9", "C1");

        assertThat(c360.domain()).isEqualTo("insurance");
        assertThat(c360.profile().displayName()).isEqualTo("Asha Rao");
        assertThat(c360.profile().organisation()).isEqualTo("Rao Traders");
        assertThat(c360.profile().phone()).isEqualTo("****3210");
        assertThat(c360.profile().email()).isEqualTo("a***@example.com");
        assertThat(c360.holdings()).singleElement().satisfies(h -> {
            assertThat(h.label()).isEqualTo("Term Life ****2345");
            assertThat(h.value()).isEqualByComparingTo("18000");
            assertThat(h.status()).isEqualTo("In force");
        });
        assertThat(c360.timeline()).extracting("channel").containsExactly("CASE", "CALL");
    }

    @Test
    void tenantsAreIsolated() {
        var crm = insuranceOrg();
        var store = new InMemoryPackStore();
        var setup = new SetupService(new SchemaScanner(crm), new AutoMapper(), store);
        var engine = new Customer360Engine(store, crm, new C360Properties(List.of("*"), "generic", 3));
        setup.scan("orgA");
        setup.approve("orgA", null);
        assertThatThrownBy(() -> engine.build("orgB", "C1")).isInstanceOf(SetupRequiredException.class);
    }
}
