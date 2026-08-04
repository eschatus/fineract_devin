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
package org.apache.fineract.notification.eventandlistener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.apache.fineract.infrastructure.core.service.TransactionBoundApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.core.JmsTemplate;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Verifies that exactly one {@link NotificationEventPublisher} bean is active for every combination of the
 * {@code activeMqEnabled} and {@code sqsEnabled} profiles, so the single-valued injection in
 * {@code NotificationConfiguration.userNotificationService} never hits a {@code NoUniqueBeanDefinitionException}.
 */
class NotificationEventPublisherProfileTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            // EnableFineractEventsCondition requires read mode disabled for the ActiveMQ/SQS publishers to be eligible.
            .withPropertyValues("fineract.mode.read-enabled=false").withUserConfiguration(MockDependencies.class,
                    SpringNotificationEventPublisher.class, ActiveMQNotificationEventPublisher.class,
                    SqsFifoNotificationEventPublisher.class);

    @Test
    void defaultProfileUsesSpringPublisher() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(NotificationEventPublisher.class);
            assertThat(context).hasSingleBean(SpringNotificationEventPublisher.class);
        });
    }

    @Test
    void activeMqProfileUsesActiveMqPublisher() {
        contextRunner.withPropertyValues("spring.profiles.active=activeMqEnabled").run(context -> {
            assertThat(context).hasSingleBean(NotificationEventPublisher.class);
            assertThat(context).hasSingleBean(ActiveMQNotificationEventPublisher.class);
        });
    }

    @Test
    void sqsProfileUsesSqsPublisher() {
        contextRunner.withPropertyValues("spring.profiles.active=sqsEnabled").run(context -> {
            assertThat(context).hasSingleBean(NotificationEventPublisher.class);
            assertThat(context).hasSingleBean(SqsFifoNotificationEventPublisher.class);
        });
    }

    @Test
    void bothProfilesFallBackToActiveMqPublisher() {
        contextRunner.withPropertyValues("spring.profiles.active=activeMqEnabled,sqsEnabled").run(context -> {
            assertThat(context).hasSingleBean(NotificationEventPublisher.class);
            assertThat(context).hasSingleBean(ActiveMQNotificationEventPublisher.class);
        });
    }

    @Configuration
    static class MockDependencies {

        @Bean
        JmsTemplate jmsTemplate() {
            return mock(JmsTemplate.class);
        }

        @Bean
        SqsClient sqsClient() {
            return mock(SqsClient.class);
        }

        @Bean
        TransactionBoundApplicationEventPublisher transactionBoundApplicationEventPublisher() {
            return mock(TransactionBoundApplicationEventPublisher.class);
        }
    }
}
