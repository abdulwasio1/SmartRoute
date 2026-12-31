
package com.smartRoute.intergrations;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class OsrmConfig {

    @Bean
    public HttpClient osrmHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Bean
    public RestClient osrmRestClient(
            @Value("${smartroute.osrm.base-url}") String baseUrl,
            HttpClient osrmHttpClient) {

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(osrmHttpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(10));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(
                        HttpHeaders.ACCEPT,
                        MediaType.APPLICATION_JSON_VALUE
                )
                .defaultHeader(
                        HttpHeaders.ACCEPT_ENCODING,
                        "identity"
                )
                .build();
    }
}
