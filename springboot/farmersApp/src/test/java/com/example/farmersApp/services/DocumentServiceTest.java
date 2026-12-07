package com.example.farmersApp.services;

import com.example.farmersApp.mongo.DocumentFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private DocumentService documentService;

    @Test
    void findsDocumentByRequestIdAndTypeInMongo() {
        DocumentFile document = DocumentFile.builder().requestId("17").type("BANK").build();
        when(mongoTemplate.find(any(Query.class), eq(DocumentFile.class))).thenReturn(List.of(document));

        List<DocumentFile> result = documentService.getDocumentsByRequestIdAndType("17", "BANK");

        assertEquals(1, result.size());
        assertSame(document, result.get(0));
        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(DocumentFile.class));
        assertEquals("17", queryCaptor.getValue().getQueryObject().getString("requestId"));
        assertEquals("BANK", queryCaptor.getValue().getQueryObject().getString("type"));
    }
}