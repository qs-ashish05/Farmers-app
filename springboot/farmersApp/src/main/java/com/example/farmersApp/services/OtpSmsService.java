package com.example.farmersApp.services;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import java.util.HashMap;
import java.util.Map;


@Service
public class OtpSmsService {

    private final boolean enabled;
    private final ObjectProvider<SnsClient> snsClientProvider;
    private final String entityId;
    private final String templateId;

    public OtpSmsService(
            @Value("${otp.sms.enabled:false}") boolean enabled,
            ObjectProvider<SnsClient> snsClientProvider,
            @Value("${aws.sns.sms.entity-id:}") String entityId,
            @Value("${aws.sns.sms.template-id:}") String templateId) {
        this.enabled = enabled;
        this.snsClientProvider = snsClientProvider;
        this.entityId = entityId;
        this.templateId = templateId;
        if (enabled && entityId.isBlank() != templateId.isBlank()) {
            throw new IllegalStateException("Both AWS SNS SMS Entity ID and Template ID must be configured together.");
        }
    }

    public boolean isPhoneNumberValid(String phoneNumber) {
        return !enabled || (phoneNumber != null && phoneNumber.matches("\\+[1-9]\\d{1,14}"));
    }

    public boolean sendOtp(String phoneNumber, String otp) {
        if (!enabled) {
            return false;
        }

        if (!isPhoneNumberValid(phoneNumber)) {
            throw new IllegalArgumentException("Phone number must be in E.164 format when SMS delivery is enabled.");
        }

        Map<String, MessageAttributeValue> messageAttributes = new HashMap<>();
        messageAttributes.put("AWS.SNS.SMS.SMSType", MessageAttributeValue.builder()
                .dataType("String")
                .stringValue("Transactional")
                .build());
        if (!entityId.isBlank()) {
            messageAttributes.put("AWS.MM.SMS.EntityId", MessageAttributeValue.builder()
                    .dataType("String")
                    .stringValue(entityId)
                    .build());
            messageAttributes.put("AWS.MM.SMS.TemplateId", MessageAttributeValue.builder()
                    .dataType("String")
                    .stringValue(templateId)
                    .build());
        }

        snsClientProvider.getObject().publish(PublishRequest.builder()
                .phoneNumber(phoneNumber)
                .message("Your Farmers App verification code is " + otp + ". It expires in 5 minutes.")
                .messageAttributes(messageAttributes)
                .build());
        return true;
    }
}