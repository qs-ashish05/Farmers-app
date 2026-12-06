package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.CustomerOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerOrderItemRepository extends JpaRepository<CustomerOrderItem, Long> {

    List<CustomerOrderItem> findAllByOrderIdOrderByIdAsc(Long orderId);

    List<CustomerOrderItem> findAllByOrderIdInOrderByOrderIdAscIdAsc(List<Long> orderIds);
}