/**
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.fineract.notification.config;

import java.net.URI;
import org.apache.commons.lang3.StringUtils;
import org.apache.fineract.infrastructure.core.condition.EnableFineractEventsCondition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

/**
 * Spring configuration providing the AWS SDK v2 {@link SqsClient} used by
 * {@link org.apache.fineract.notification.eventandlistener.SqsFifoNotificationEventPublisher}. Activated by the {@code
 * sqsEnabled} profile, mirroring how {@link MessagingConfiguration} is activated by the {@code activeMqEnabled}
 * profile.
 */
@Configuration
@Profile("sqsEnabled & !activeMqEnabled")
@Conditional(EnableFineractEventsCondition.class)
public class SqsConfiguration {

    @Bean
    @ConditionalOnMissingBean(SqsClient.class)
    public SqsClient sqsClient(@Value("${fineract.notification.sqs.region:}") final String region,
            @Value("${fineract.notification.sqs.endpoint:}") final String endpoint) {
        final SqsClientBuilder builder = SqsClient.builder().credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (StringUtils.isNotBlank(region)) {
            builder.region(Region.of(region));
        }
        if (StringUtils.isNotBlank(endpoint)) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }
}
