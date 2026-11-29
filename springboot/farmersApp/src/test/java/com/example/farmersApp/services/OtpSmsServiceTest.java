package com.example.farmersApp.services;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class OtpSmsServiceTest {

    @Test
    void doesNotUseAwsWhenSmsIsDisabled() {
        ObjectProvider<SnsClient> snsClientProvider = mock(ObjectProvider.class);
        OtpSmsService service = new OtpSmsService(false, snsClientProvider, "", "");

        assertFalse(service.sendOtp("+14155552671", "1234"));
        verifyNoInteractions(snsClientProvider);
    }

    @Test
    void publishesTransactionalSmsWhenEnabled() {
        ObjectProvider<SnsClient> snsClientProvider = mock(ObjectProvider.class);
        SnsClient snsClient = mock(SnsClient.class);
        when(snsClientProvider.getObject()).thenReturn(snsClient);
        OtpSmsService service = new OtpSmsService(true, snsClientProvider, "", "");

        assertTrue(service.sendOtp("+14155552671", "1234"));

        ArgumentCaptor<PublishRequest> requestCaptor = ArgumentCaptor.forClass(PublishRequest.class);
        verify(snsClient).publish(requestCaptor.capture());
        PublishRequest request = requestCaptor.getValue();
        assertEquals("+14155552671", request.phoneNumber());
        assertEquals("Your Farmers App verification code is 1234. It expires in 5 minutes.", request.message());
        assertEquals("Transactional", request.messageAttributes().get("AWS.SNS.SMS.SMSType").stringValue());
    }

    @Test
    void rejectsNonE164PhoneNumberWhenSmsIsEnabled() {
        ObjectProvider<SnsClient> snsClientProvider = mock(ObjectProvider.class);
        OtpSmsService service = new OtpSmsService(true, snsClientProvider, "", "");

        assertThrows(IllegalArgumentException.class, () -> service.sendOtp("4155552671", "1234"));
        verifyNoInteractions(snsClientProvider);
    }

    @Test
    void requiresBothIndianDltIdentifiersWhenSmsIsEnabled() {
        ObjectProvider<SnsClient> snsClientProvider = mock(ObjectProvider.class);

        assertThrows(IllegalStateException.class, () -> new OtpSmsService(true, snsClientProvider, "entity-123", ""));
        verifyNoInteractions(snsClientProvider);
    }

    @Test
    void includesIndianDltIdentifiersWhenConfigured() {
        ObjectProvider<SnsClient> snsClientProvider = mock(ObjectProvider.class);
        SnsClient snsClient = mock(SnsClient.class);
        when(snsClientProvider.getObject()).thenReturn(snsClient);
        OtpSmsService service = new OtpSmsService(true, snsClientProvider, "entity-123", "template-456");

        service.sendOtp("+919876543210", "1234");

        ArgumentCaptor<PublishRequest> requestCaptor = ArgumentCaptor.forClass(PublishRequest.class);
        verify(snsClient).publish(requestCaptor.capture());
        PublishRequest request = requestCaptor.getValue();
        assertEquals("entity-123", request.messageAttributes().get("AWS.MM.SMS.EntityId").stringValue());
        assertEquals("template-456", request.messageAttributes().get("AWS.MM.SMS.TemplateId").stringValue());
    }
}