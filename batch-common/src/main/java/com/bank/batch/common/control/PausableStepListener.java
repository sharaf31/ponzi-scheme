package com.bank.batch.common.control;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PausableStepListener implements StepExecutionListener {

    private final BatchControlState controlState;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        // Check if paused before starting step
        checkPaused();
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        return stepExecution.getExitStatus();
    }

    private void checkPaused() {
        while (controlState.isPaused()) {
            try {
                log.info("Batch is paused, waiting...");
                Thread.sleep(1000); // Check every second
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while paused", e);
                break;
            }
        }
    }
}
