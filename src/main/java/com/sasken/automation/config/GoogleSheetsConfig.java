package com.sasken.automation.config;


import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import org.springframework.context.annotation.Lazy;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.http.HttpCredentialsAdapter;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.util.List;

@Configuration
public class GoogleSheetsConfig {




    @Bean
    public Sheets sheets(OAuth2AuthorizedClientService clientService)
            throws Exception {

        HttpTransport transport =
                GoogleNetHttpTransport.newTrustedTransport();

        HttpRequestInitializer initializer = request -> {

            Authentication auth =
                    SecurityContextHolder.getContext().getAuthentication();

            if (auth instanceof OAuth2AuthenticationToken oauth) {

                OAuth2AuthorizedClient client =
                        clientService.loadAuthorizedClient(
                                oauth.getAuthorizedClientRegistrationId(),
                                oauth.getName()
                        );

                if (client != null && client.getAccessToken() != null) {

                    String tokenValue =
                            client.getAccessToken().getTokenValue();

                    GoogleCredentials credentials =
                            GoogleCredentials.create(
                                    new AccessToken(tokenValue, null)
                            ).createScoped(
                                    List.of(SheetsScopes.SPREADSHEETS)
                            );

                    new HttpCredentialsAdapter(credentials)
                            .initialize(request);
                }
            }
        };

        return new Sheets.Builder(
                transport,
                GsonFactory.getDefaultInstance(),
                initializer
        )
        .setApplicationName("Automation")
        .build();
    }
}
