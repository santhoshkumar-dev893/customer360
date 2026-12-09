package com.c360;

import static com.c360.FakeCrm.f;
import static com.c360.FakeCrm.lookup;
import static com.c360.FakeCrm.pick;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.c360.config.C360Properties;
import com.c360.pack.DomainPack;
import com.c360.pack.InMemoryPackStore;
import com.c360.security.ApiAccessException;
import com.c360.security.DevAccess;
import com.c360.setup.AutoMapper;
import com.c360.setup.SchemaScanner;
import com.c360.setup.SetupService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class SecurityTest {
    private static FakeCrm bank() {
        return FakeCrm.withBasics()
                .module("Bank_Accounts", "Bank Accounts", f("Name", "Account Name", "text"),
                        f("Account_Number", "Account Number", "text"), f("Balance", "Balance", "currency"),
                        f("IFSC_Code", "IFSC Code", "text"), pick("Account_Status", "Account Status", "Active"),
                        lookup("Customer", "Customer", "Contacts"))
                .module("Loans", "Loans", f("Name", "Loan Name", "text"), f("EMI", "EMI", "currency"),
                        f("Outstanding_Amount", "Outstanding Amount", "currency"), lookup("Borrower", "Borrower", "Contacts"));
    }

    @Test
    void approvingAnEditedPackCannotRemoveMasking() {
        var store = new InMemoryPackStore();
        var setup = new SetupService(new SchemaScanner(), new AutoMapper(), store, EngineTest.PROPS);
        var proposal = setup.scan("bank1", bank());
        assertThat(proposal.maskedFields()).isNotEmpty();

        var stripped = new DomainPack(proposal.tenantId(), proposal.domain(), proposal.confidence(), proposal.status(),
                proposal.customer(), proposal.holdings(), proposal.timeline(), Set.of(), proposal.layout(), proposal.evidence());
        var approved = setup.approve("bank1", stripped);
        assertThat(approved.maskedFields()).containsAll(proposal.maskedFields());
    }

    @Test
    void approvingAnotherOrgsPackIsRefused() {
        var store = new InMemoryPackStore();
        var setup = new SetupService(new SchemaScanner(), new AutoMapper(), store, EngineTest.PROPS);
        var proposal = setup.scan("bank1", bank());
        setup.scan("bank2", bank());
        assertThatThrownBy(() -> setup.approve("bank2", proposal)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rescanKeepsTheLivePackUntilApproved() {
        var store = new InMemoryPackStore();
        var props = new C360Properties(List.of("*"), "generic", 3, false, null, 1, 1000);
        var setup = new SetupService(new SchemaScanner(), new AutoMapper(), store, props);
        setup.scan("bank1", bank());
        setup.approve("bank1", null);
        store.saveProposal(store.find("bank1").orElseThrow().withStatus(DomainPack.Status.PROPOSED));
        assertThat(store.find("bank1").orElseThrow().status()).isEqualTo(DomainPack.Status.APPROVED);
    }

    @Test
    void scansAreRateLimitedPerOrg() {
        var setup = new SetupService(new SchemaScanner(), new AutoMapper(), new InMemoryPackStore(), EngineTest.PROPS);
        setup.scan("bank1", bank());
        assertThatThrownBy(() -> setup.scan("bank1", bank()))
                .isInstanceOf(ApiAccessException.class).hasMessageContaining("scan just ran");
        setup.scan("bank2", bank());   // other orgs are not affected
    }

    @Test
    void packStoreHasACap() {
        var store = new InMemoryPackStore(new C360Properties(List.of("*"), "generic", 3, false, null, 60, 2));
        var pack = new DomainPack("a", "generic", 0, DomainPack.Status.PROPOSED, null, List.of(), List.of(), Set.of(), null, List.of());
        store.saveProposal(pack);
        store.saveProposal(new DomainPack("b", "generic", 0, DomainPack.Status.PROPOSED, null, List.of(), List.of(), Set.of(), null, List.of()));
        assertThatThrownBy(() -> store.saveProposal(new DomainPack("c", "generic", 0, DomainPack.Status.PROPOSED,
                null, List.of(), List.of(), Set.of(), null, List.of()))).isInstanceOf(IllegalStateException.class);
        store.saveProposal(pack);   // an existing org can still update
    }

    @Test
    void devModeIsOffByDefault() {
        var dev = new DevAccess(EngineTest.PROPS);
        var local = new MockHttpServletRequest();
        local.setRemoteAddr("127.0.0.1");
        assertThat(dev.callerFor(local)).isNull();
    }

    @Test
    void devModeOnlyServesThisMachineWithoutAProxy() {
        var dev = new DevAccess(new C360Properties(List.of("*"), "generic", 3, true, "org1", 60, 1000));
        var local = new MockHttpServletRequest();
        local.setRemoteAddr("127.0.0.1");
        assertThat(dev.callerFor(local).orgId()).isEqualTo("org1");

        var remote = new MockHttpServletRequest();
        remote.setRemoteAddr("203.0.113.9");
        assertThat(dev.callerFor(remote)).isNull();

        var proxied = new MockHttpServletRequest();
        proxied.setRemoteAddr("127.0.0.1");
        proxied.addHeader("X-Forwarded-For", "203.0.113.9");
        assertThat(dev.callerFor(proxied)).isNull();
    }
}
