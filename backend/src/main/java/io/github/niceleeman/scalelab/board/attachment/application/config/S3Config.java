package io.github.niceleeman.scalelab.board.attachment.application.config;



import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class S3Config {

    @Bean
    public S3Presigner s3Presigner(){
        return S3Presigner.create();
    }

    @Bean
    public S3Client s3Client() { return S3Client.create(); }
}
