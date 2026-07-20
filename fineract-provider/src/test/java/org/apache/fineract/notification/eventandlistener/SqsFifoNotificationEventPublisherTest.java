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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.apache.fineract.notification.data.NotificationData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

@ExtendWith(MockitoExtension.class)
class SqsFifoNotificationEventPublisherTest {

    private static final String QUEUE_URL = "https://sqs.us-east-1.amazonaws.com/123456789012/notifications.fifo";
    private static final String DEFAULT_GROUP_ID = "fineract-notifications";

    @Mock
    private SqsClient sqsClient;

    private SqsFifoNotificationEventPublisher underTest;

    @BeforeEach
    void setUp() {
        underTest = new SqsFifoNotificationEventPublisher(sqsClient, QUEUE_URL, DEFAULT_GROUP_ID);
    }

    @Test
    void shouldSendImmediatelyWhenNoActiveTransaction() {
        NotificationData notificationData = new NotificationData();

        underTest.broadcastNotification(notificationData);

        ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient).sendMessage(captor.capture());
        SendMessageRequest request = captor.getValue();
        assertThat(request.queueUrl()).isEqualTo(QUEUE_URL);
        assertThat(request.messageGroupId()).isEqualTo(DEFAULT_GROUP_ID);
        assertThat(request.messageDeduplicationId()).isNotBlank();
        assertThat(request.messageBody()).isNotBlank();
    }

    @Test
    void shouldUseTenantIdentifierAsMessageGroupIdWhenPresent() {
        NotificationData notificationData = new NotificationData().setTenantIdentifier("tenantA");

        underTest.broadcastNotification(notificationData);

        ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient).sendMessage(captor.capture());
        assertThat(captor.getValue().messageGroupId()).isEqualTo("tenantA");
    }

    @Test
    void shouldDeriveContentBasedDeduplicationIdFromBody() {
        NotificationData first = new NotificationData().setObjectId(1L);
        NotificationData second = new NotificationData().setObjectId(2L);

        underTest.broadcastNotification(first);
        underTest.broadcastNotification(second);

        ArgumentCaptor<SendMessageRequest> captor = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient, org.mockito.Mockito.times(2)).sendMessage(captor.capture());
        assertThat(captor.getAllValues().get(0).messageDeduplicationId())
                .isNotEqualTo(captor.getAllValues().get(1).messageDeduplicationId());
    }

    @Test
    void shouldDeferSendingUntilAfterCommitWhenTransactionIsActive() {
        NotificationData notificationData = new NotificationData();

        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            underTest.broadcastNotification(notificationData);

            // Should not have sent yet
            verify(sqsClient, never()).sendMessage(any(SendMessageRequest.class));

            // Trigger afterCommit manually
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());

            verify(sqsClient).sendMessage(any(SendMessageRequest.class));
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
