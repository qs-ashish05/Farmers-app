package com.example.farmersApp;

import com.example.farmersApp.master.repositories.ProductRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

@SpringBootTest
class FarmersAppApplicationTests {

	@Autowired
	private ProductRepository productRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void catalogSearchAcceptsOmittedTextFilters() {
		var result = productRepository.searchCatalog(
				"", "", "", "", "", "", null, null, false, PageRequest.of(0, 1));

		Assertions.assertNotNull(result);
	}

}
