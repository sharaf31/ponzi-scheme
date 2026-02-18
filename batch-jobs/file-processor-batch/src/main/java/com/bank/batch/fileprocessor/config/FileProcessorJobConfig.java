package com.bank.batch.fileprocessor.config;

import com.bank.batch.common.monitoring.MonitoringJobExecutionListener;
import com.bank.batch.common.monitoring.MonitoringStepExecutionListener;
import com.bank.batch.fileprocessor.model.InputRecord;
import com.bank.batch.fileprocessor.model.ProcessedRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.database.JdbcBatchItemWriter;
import org.springframework.batch.item.database.builder.JdbcBatchItemWriterBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.time.LocalDateTime;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class FileProcessorJobConfig {

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;
    private final MonitoringJobExecutionListener jobListener;
    private final MonitoringStepExecutionListener stepListener;

    @Bean
    public Job fileProcessorJob(Step processFileStep) {
        return new JobBuilder("fileProcessorJob", jobRepository)
            .incrementer(new RunIdIncrementer())
            .listener(jobListener)
            .start(processFileStep)
            .build();
    }

    @Bean
    public Step processFileStep(
            FlatFileItemReader<InputRecord> reader,
            ItemProcessor<InputRecord, ProcessedRecord> processor,
            JdbcBatchItemWriter<ProcessedRecord> writer) {

        return new StepBuilder("processFileStep", jobRepository)
            .<InputRecord, ProcessedRecord>chunk(100, transactionManager)
            .reader(reader)
            .processor(processor)
            .writer(writer)
            .faultTolerant()
            .retryLimit(3)
            .retry(Exception.class)
            .skipLimit(10)
            .skip(Exception.class)
            .listener(stepListener)
            .build();
    }

    @Bean
    @StepScope
    public FlatFileItemReader<InputRecord> reader(
            @Value("#{jobParameters['inputFile']}") String inputFile) {

      //  log.info("Creating reader for file: {}", inputFile);

        return new FlatFileItemReaderBuilder<InputRecord>()
            .name("fileReader")
            .resource(new FileSystemResource(inputFile))
            .delimited()
            .delimiter(",")
            .names("id", "name", "amount", "date")
            .targetType(InputRecord.class)
            .linesToSkip(1) // Skip header
            .build();
    }

    @Bean
    public ItemProcessor<InputRecord, ProcessedRecord> processor() {
        return input -> {
         //   log.debug("Processing record: {}", input.getId());

            return ProcessedRecord.builder()
                .id(input.getId())
                .name(input.getName().toUpperCase())
                .amount(input.getAmount())
                .originalDate(input.getDate())
                .processedDate(LocalDateTime.now())
                .status("PROCESSED")
                .build();
        };
    }

    @Bean
    public JdbcBatchItemWriter<ProcessedRecord> writer() {
        return new JdbcBatchItemWriterBuilder<ProcessedRecord>()
            .dataSource(dataSource)
            .sql("""
                INSERT INTO processed_records 
                (id, name, amount, original_date, processed_date, status)
                VALUES 
                (:id, :name, :amount, :originalDate, :processedDate, :status)
                """)
            .beanMapped()
            .build();
    }
}
