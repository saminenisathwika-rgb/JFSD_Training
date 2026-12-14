package com.ChennaiRideApp_OOPs;

import com.ChennaiRideApp_OOPs.document.SimulationRunDocument;
import com.ChennaiRideApp_OOPs.service.RidePersistenceService;
import com.ridehailing.check.SelfCheck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ChennaiRideAppOoPsApplicationTests {

    @Autowired
    private RidePersistenceService ridePersistenceService;

    @Test
    void contextLoads() {
    }

    @Test
    void coreOopsSelfCheckPassesAllChecks() throws Exception {
        SelfCheck sc = new SelfCheck();
        sc.runAll();
        assertTrue(sc.getPassed() >= 25, "Expected at least 25 passing checks");
        assertEquals(0, sc.getFailed(), "Expected zero failed SelfCheck assertions");
    }

    @Test
    void mongodbPersistenceStoresBalancedSimulation() {
        SimulationRunDocument run = ridePersistenceService.runAndPersistSimulation();
        assertNotNull(run.getId());
        assertTrue(run.isBooksBalanced(), "Simulation books must balance");
        assertTrue(run.getTotalRides() > 0, "Expected persisted rides");
        assertFalse(ridePersistenceService.getAllCustomers().isEmpty());
        assertFalse(ridePersistenceService.getAllCaptains().isEmpty());
        assertFalse(ridePersistenceService.getAllRides().isEmpty());
    }
}
