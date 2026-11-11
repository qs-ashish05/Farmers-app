package com.example.farmersApp.master.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "dms_document")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DmsDocument {

    @Id
    @Column(name = "document_number", nullable = false)
    private String documentNumber;

    @Column(name = "pan_doc")
    private String panDoc;

    @Column(name = "bank_doc")
    private String bankDoc;
}
