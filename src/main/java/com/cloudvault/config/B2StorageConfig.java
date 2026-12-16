package com.cloudvault.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

@Configuration
public class B2StorageConfig {

    @Value("${cloudvault.storage.b2.endpoint}")
    private String endpoint;

    @Value("${cloudvault.storage.b2.region}")
    private String region;

    @Value("${B2_PRIMARY_KEY_ID}")
    private String primaryKeyId;

    @Value("${B2_PRIMARY_APPLICATION_KEY}")
    private String primaryApplicationKey;

    @Value("${B2_BACKUP_KEY_ID}")
    private String backupKeyId;

    @Value("${B2_BACKUP_APPLICATION_KEY}")
    private String backupApplicationKey;

    @Bean
    public S3Client primaryS3Client() {
        return createClient(primaryKeyId, primaryApplicationKey);
    }

    @Bean
    public S3Client backupS3Client() {
        return createClient(backupKeyId, backupApplicationKey);
    }

    private S3Client createClient(String keyId, String applicationKey) {

        AwsBasicCredentials credentials =
                AwsBasicCredentials.create(keyId, applicationKey);

        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(
                        StaticCredentialsProvider.create(credentials)
                )
                .serviceConfiguration(
                        S3Configuration.builder()
                                .pathStyleAccessEnabled(true)
                                .build()
                )
                .build();
    }
}