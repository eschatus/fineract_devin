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

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.fineract.infrastructure.core.condition.EnableFineractEventsCondition;
import org.apache.fineract.notification.data.NotificationData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

/**
 * Publishes {@link NotificationData} to an AWS SQS FIFO queue using AWS SDK v2. This is the SQS counterpart to
 * {@link ActiveMQNotificationEventPublisher} and is activated by the {@code sqsEnabled} Spring profile.
 */
@Service
@Profile("sqsEnabled & !activeMqEnabled")
@Conditional(EnableFineractEventsCondition.class)
@Slf4j
public class SqsFifoNotificationEventPublisher implements NotificationEventPublisher {

    private final SqsClient sqsClient;
    private final Gson gson;
    private final String queueUrl;
    private final String defaultMessageGroupId;

    public SqsFifoNotificationEventPublisher(final SqsClient sqsClient,
            @Value("${fineract.notification.sqs.queue-url:}") final String queueUrl,
            @Value("${fineract.notification.sqs.message-group-id:fineract-notifications}") final String defaultMessageGroupId) {
        this.sqsClient = sqsClient;
        this.gson = new Gson();
        this.queueUrl = queueUrl;
        this.defaultMessageGroupId = defaultMessageGroupId;
    }

    @Override
    public void broadcastNotification(final NotificationData notificationData) {
        if (TransactionSynchronizationManager.isActualTransactionActive() && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

                @Override
                public void afterCommit() {
                    try {
                        send(notificationData);
                    } catch (Exception e) {
                        log.error("Error while sending SQS notification event after transaction commit", e);
                    }
                }
            });
            return;
        }
        send(notificationData);
    }

    private void send(final NotificationData notificationData) {
        final String messageBody = gson.toJson(notificationData);
        final SendMessageRequest request = SendMessageRequest.builder().queueUrl(queueUrl).messageBody(messageBody)
                .messageGroupId(resolveMessageGroupId(notificationData)).messageDeduplicationId(deduplicationId(messageBody)).build();
        sqsClient.sendMessage(request);
    }

    private String resolveMessageGroupId(final NotificationData notificationData) {
        final String tenantIdentifier = notificationData.getTenantIdentifier();
        return StringUtils.isBlank(tenantIdentifier) ? defaultMessageGroupId : tenantIdentifier;
    }

    /**
     * Derives a content-based deduplication id so that identical payloads sent within the FIFO deduplication window are
     * collapsed into a single delivery even when the queue itself does not have content-based deduplication enabled.
     */
    private String deduplicationId(final String messageBody) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[] hash = digest.digest(messageBody.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
