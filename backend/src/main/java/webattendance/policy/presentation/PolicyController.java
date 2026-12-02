package webattendance.policy.presentation;

import java.util.Map;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import webattendance.policy.domain.LaborPolicies;
import webattendance.worker.domain.WorkerType;

@RestController
class PolicyController {
    record PoliciesResponse(int lunchMinutes, int justificationDeadlineBusinessDays, int maxDocumentMb,
                            Map<WorkerType, Integer> overtimeThresholdMinutes) {}

    @GetMapping("/api/v1/policies")
    @Operation(summary = "Consultar las reglas laborales vigentes")
    PoliciesResponse current() {
        return new PoliciesResponse(LaborPolicies.LUNCH_MINUTES, LaborPolicies.JUSTIFICATION_DEADLINE_BUSINESS_DAYS,
                LaborPolicies.MAX_DOCUMENT_MB, LaborPolicies.OVERTIME_THRESHOLD_MINUTES);
    }
}
