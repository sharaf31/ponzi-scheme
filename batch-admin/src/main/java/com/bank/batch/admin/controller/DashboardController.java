package com.bank.batch.admin.controller;

import com.bank.batch.admin.service.BatchRegistryService;
import com.bank.batch.admin.service.JobExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final BatchRegistryService registryService;
    private final JobExecutionService jobExecutionService;

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("batches", registryService.getAllBatchSummaries());
        model.addAttribute("runningJobs", jobExecutionService.getRunningJobs());
        return "dashboard";
    }

    @GetMapping("/batches/{batchId}")
    public String batchDetails(@PathVariable String batchId, Model model) {
        registryService.getBatchDetails(batchId).ifPresent(details -> {
            model.addAttribute("batch", details);
            model.addAttribute("stats", jobExecutionService.getStats(batchId));
        });
        return "batch-details";
    }
}
