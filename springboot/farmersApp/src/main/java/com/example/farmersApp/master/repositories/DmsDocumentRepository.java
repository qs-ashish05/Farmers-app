package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.DmsDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DmsDocumentRepository extends JpaRepository<DmsDocument, String> {
}
