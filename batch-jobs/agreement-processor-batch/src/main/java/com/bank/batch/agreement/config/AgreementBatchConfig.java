package com.bank.batch.agreement.config;

import com.bank.batch.agreement.dto.AgreementInputRecord;
import com.bank.batch.agreement.dto.ProcessedRecord;
import com.bank.batch.agreement.entity.AgreementRecord;
import com.bank.batch.agreement.listener.AgreementJobExecutionListener;
import com.bank.batch.agreement.listener.AgreementSkipListener;
import com.bank.batch.agreement.processor.AgreementItemProcessor;
import com.bank.batch.common.control.PausableStepListener;
import com.bank.batch.common.monitoring.MonitoringJobExecutionListener;
import com.bank.batch.agreement.repository.AgreementRecordRepository;
import com.bank.batch.agreement.service.KafkaProducerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.ItemStreamReader;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.ReaderNotOpenException;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.File;
import java.util.Arrays;

@Slf4j
@Configuration
@EnableBatchProcessing
public class AgreementBatchConfig {

    @Value("${batch.input.directory}")
    private String inputDirectory;

    @Value("${batch.processing.chunk-size}")
    private int chunkSize;

    // ItemReader - Reads from input file
    @Bean
    @StepScope
    public ItemStreamReader<AgreementInputRecord> agreementFileReader(
            @Value("#{jobParameters['inputFile']}") String inputFilePath) {
        File inputFile = resolveInputFile(inputFilePath);
        File effectiveInputFile = inputFile;
        if (effectiveInputFile == null) {
            log.info("No CSV files found in input directory: {}. Skipping processing for this execution.", inputDirectory);
            effectiveInputFile = new File(inputDirectory, "__no_input__.csv");
        }
        log.info("Reading from file: {}", effectiveInputFile.getAbsolutePath());

        return new FlatFileItemReaderBuilder<AgreementInputRecord>()
                .name("agreementFileReader")
                .resource(new FileSystemResource(effectiveInputFile))
                .strict(false)
                .lineMapper((line, lineNumber) -> AgreementInputRecord.builder()
                        .agreementId(line.trim())
                        .lineNumber((long) lineNumber)
                        .build())
                .linesToSkip(0) // No header to skip
                .build();
    }

    private File resolveInputFile(String inputFilePath) {
        if (inputFilePath != null && !inputFilePath.isBlank()) {
            File paramFile = new File(inputFilePath);
            if (paramFile.exists() && paramFile.isFile()) {
                return paramFile;
            }
            log.warn("Input file from job parameter does not exist: {}", inputFilePath);
            return null;
        }

        File inputDir = new File(inputDirectory);
        File[] files = inputDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".csv"));
        if (files == null || files.length == 0) {
            return null;
        }

        return Arrays.stream(files)
                .sorted((left, right) -> left.getName().compareToIgnoreCase(right.getName()))
                .findFirst()
                .orElse(files[0]);
    }

    // ItemProcessor - Already created in AgreementItemProcessor
    @Bean
    public ItemProcessor<AgreementInputRecord, ProcessedRecord> agreementProcessor(AgreementItemProcessor processor) {
        return processor;
    }

    // ItemWriter - Writes to database and Kafka
    @Bean
    public ItemWriter<ProcessedRecord> agreementWriter(
            AgreementRecordRepository repository,
            KafkaProducerService kafkaProducerService) {

        return items -> {
            for (ProcessedRecord item : items) {
                try {
                    // Save to database
                    AgreementRecord record = AgreementRecord.builder()
                            .agreement(item.getAgreement())
                            .time(item.getTime())
                            .name(item.getName())
                            .build();

                    repository.save(record);
                    log.debug("Saved record to database: {}", record);

                    // Send to Kafka
                    kafkaProducerService.sendRecord(item);

                } catch (Exception e) {
                    log.error("Error writing record: {}", e.getMessage(), e);
                    throw e;
                }
            }
        };
    }

    // Step configuration
    @Bean
    public Step agreementProcessingStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            ItemStreamReader<AgreementInputRecord> agreementFileReader,
            ItemProcessor<AgreementInputRecord, ProcessedRecord> agreementProcessor,
            ItemWriter<ProcessedRecord> agreementWriter,
            AgreementSkipListener skipListener,
            PausableStepListener pausableStepListener) {

        return new StepBuilder("agreementProcessingStep", jobRepository)
                .<AgreementInputRecord, ProcessedRecord>chunk(chunkSize, transactionManager)
                .reader(agreementFileReader)
                .processor(agreementProcessor)
                .writer(agreementWriter)
                .faultTolerant()
                .skip(Exception.class)
                .noSkip(ReaderNotOpenException.class)
                .skipLimit(Integer.MAX_VALUE) // Skip all errors, they will be logged
                .listener(skipListener)
                .listener(pausableStepListener)  // enables pause/resume control
                .stream(agreementFileReader)
                .build();
    }

    // Job configuration
    @Bean
    public Job agreementProcessingJob(
            JobRepository jobRepository,
            Step agreementProcessingStep,
            MonitoringJobExecutionListener monitoringJobExecutionListener,
            AgreementJobExecutionListener jobExecutionListener) {

        return new JobBuilder("agreementProcessingJob", jobRepository)
                .start(agreementProcessingStep)
                .listener(monitoringJobExecutionListener)
                .listener(jobExecutionListener)
                .build();
    }
}
