package com.example.farmersApp.services;

import com.example.farmersApp.enums.OrderStatus;
import com.example.farmersApp.enums.PaymentAttemptStatus;
import com.example.farmersApp.enums.PaymentStatus;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.CartItem;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.models.CustomerOrder;
import com.example.farmersApp.master.models.CustomerOrderItem;
import com.example.farmersApp.master.models.PaymentAttempt;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.CartItemRepository;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import com.example.farmersApp.master.repositories.CustomerOrderItemRepository;
import com.example.farmersApp.master.repositories.CustomerOrderRepository;
import com.example.farmersApp.master.repositories.PaymentAttemptRepository;
import com.example.farmersApp.master.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerOrderServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ContactDetailsRepository contactDetailsRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CustomerOrderRepository customerOrderRepository;

    @Mock
    private CustomerOrderItemRepository customerOrderItemRepository;

    @Mock
    private PaymentAttemptRepository paymentAttemptRepository;

    @InjectMocks
    private CustomerOrderService customerOrderService;

    @Test
    void farmerSalesIncludePartiesLocationsItemsAndPaymentDetails() {
        AppUser farmer = AppUser.builder()
                .userId("farmer-2")
                .fullName("Farmer Name")
                .role(Roles.FARMER)
                .isActive(true)
                .address(Address.builder()
                        .line1("Farm Road")
                        .line2("Farm Gate")
                        .city("Nashik")
                        .state("Maharashtra")
                        .pincode("422001")
                        .build())
                .build();
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentAttemptId(700L)
                .status(OrderStatus.SHIPPED)
                .paymentStatus(PaymentStatus.PAID)
                .totalAmount(new BigDecimal("40.00"))
                .shippingLine1("12 Main Road")
                .shippingLine2("Apartment 4")
                .shippingCity("Pune")
                .shippingState("Maharashtra")
                .shippingPincode("411001")
                .createdAt(LocalDateTime.of(2026, 12, 1, 10, 30))
                .build();
        CustomerOrderItem item = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .productName("Tomato")
                .unit("kg")
                .quantity(new BigDecimal("2.000"))
                .unitPrice(new BigDecimal("20.00"))
                .lineTotal(new BigDecimal("40.00"))
                .confirmedDate(LocalDate.of(2026, 12, 1))
                .confirmedTime(java.time.LocalTime.of(9, 5, 7))
                .build();
        PaymentAttempt attempt = PaymentAttempt.builder()
                .id(700L)
                .amount(new BigDecimal("85.00"))
                .razorpayOrderId("rzp-order-700")
                .razorpayPaymentId("rzp-payment-700")
                .build();
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(farmer));
        when(appUserRepository.findAllById(List.of("buyer-1"))).thenReturn(List.of(buyer()));
        when(customerOrderRepository.findAllBySellerUserIdOrderByCreatedAtDesc("farmer-2"))
                .thenReturn(List.of(order));
        when(contactDetailsRepository.findAllById(any())).thenReturn(List.of(
                ContactDetails.builder().userId("farmer-2").emailId("farmer@example.com").phoneNumber("111").build(),
                ContactDetails.builder().userId("buyer-1").emailId("buyer@example.com").phoneNumber("222").build()));
        when(customerOrderItemRepository.findAllByOrderIdInOrderByOrderIdAscIdAsc(List.of(900L)))
                .thenReturn(List.of(item));
        when(paymentAttemptRepository.findAllById(List.of(700L))).thenReturn(List.of(attempt));

        var response = customerOrderService.getFarmerSales("farmer-2", "farmer-2");

        assertEquals(1, response.size());
        assertEquals("Farmer Name", response.get(0).seller().fullName());
        assertEquals("farmer@example.com", response.get(0).seller().email());
        assertEquals("buyer-1", response.get(0).buyer().userId());
        assertEquals("buyer@example.com", response.get(0).buyer().email());
        assertEquals("Farm Road", response.get(0).pickupLocation().line1());
        assertEquals("12 Main Road", response.get(0).deliveryLocation().line1());
        assertEquals(new BigDecimal("40.00"), response.get(0).orderAmount());
        assertEquals(new BigDecimal("85.00"), response.get(0).checkoutAmount());
        assertEquals(PaymentStatus.PAID, response.get(0).paymentStatus());
        assertEquals("rzp-payment-700", response.get(0).razorpayPaymentId());
        assertEquals("Tomato", response.get(0).items().get(0).productName());
        assertEquals(new BigDecimal("40.00"), response.get(0).items().get(0).lineTotal());
        assertEquals(LocalDate.of(2026, 12, 1), response.get(0).items().get(0).confirmedDate());
        assertEquals(java.time.LocalTime.of(9, 5, 7), response.get(0).items().get(0).confirmedTime());
    }

    @Test
    void farmerSalesOnlyIncludePaidOrders() {
        AppUser farmer = AppUser.builder()
                .userId("farmer-2")
                .role(Roles.FARMER)
                .isActive(true)
                .build();
        List<CustomerOrder> orders = List.of(
                orderWithPaymentStatus(901L, PaymentStatus.PAID),
                orderWithPaymentStatus(902L, PaymentStatus.PENDING),
                orderWithPaymentStatus(903L, PaymentStatus.PENDING_MANUAL),
                orderWithPaymentStatus(904L, PaymentStatus.FAILED),
                orderWithPaymentStatus(905L, PaymentStatus.EXPIRED));
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(farmer));
        when(appUserRepository.findAllById(List.of("buyer-1"))).thenReturn(List.of(buyer()));
        when(customerOrderRepository.findAllBySellerUserIdOrderByCreatedAtDesc("farmer-2"))
                .thenReturn(orders);
        when(contactDetailsRepository.findAllById(any())).thenReturn(List.of());
        when(customerOrderItemRepository.findAllByOrderIdInOrderByOrderIdAscIdAsc(any()))
                .thenReturn(List.of());

        var response = customerOrderService.getFarmerSales("farmer-2", "farmer-2");

        assertEquals(1, response.size());
        assertEquals(901L, response.get(0).orderId());
        assertEquals(PaymentStatus.PAID, response.get(0).paymentStatus());
        verify(paymentAttemptRepository, never()).findAllById(any());
    }

    @Test
    void farmerCannotQuerySalesUsingAnotherUserId() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> customerOrderService.getFarmerSales("farmer-2", "farmer-3"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(customerOrderRepository, never()).findAllBySellerUserIdOrderByCreatedAtDesc(any());
    }

    @Test
    void checkoutReservesStockCreatesPendingSellerOrderAndClearsCart() {
        CartItem cartItem = CartItem.builder()
                .buyerUserId("buyer-1")
                .productId(12L)
                .quantity(new BigDecimal("2.000"))
                .build();
        Product product = product(12L, "farmer-2", "5.000");
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer()));
        when(cartItemRepository.findAllByBuyerUserIdForUpdate("buyer-1")).thenReturn(List.of(cartItem));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L))).thenReturn(List.of(product));
        when(paymentAttemptRepository.save(any(PaymentAttempt.class))).thenAnswer(invocation -> {
            PaymentAttempt attempt = invocation.getArgument(0);
            attempt.setId(700L);
            return attempt;
        });
        when(customerOrderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            order.setId(900L);
            return order;
        });
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L))
                .thenReturn(List.of(CustomerOrderItem.builder()
                        .orderId(900L)
                        .productId(12L)
                        .productName("Tomato")
                        .unit("kg")
                        .quantity(new BigDecimal("2.000"))
                        .unitPrice(new BigDecimal("20.00"))
                        .lineTotal(new BigDecimal("40.00"))
                        .build()));

        var reservation = customerOrderService.reserveCheckout("buyer-1");

        assertEquals(700L, reservation.paymentAttemptId());
        assertEquals(new BigDecimal("40.00"), reservation.totalAmount());
        assertEquals(1, reservation.orders().size());
        assertEquals(900L, reservation.orders().get(0).orderId());
        assertEquals(700L, reservation.orders().get(0).paymentAttemptId());
        assertNull(reservation.orders().get(0).razorpayOrderId());
        assertNull(reservation.orders().get(0).razorpayPaymentId());
        assertEquals("farmer-2", reservation.orders().get(0).sellerUserId());
        assertEquals(OrderStatus.PLACED, reservation.orders().get(0).status());
        assertEquals(PaymentStatus.PENDING, reservation.orders().get(0).paymentStatus());
        assertEquals(new BigDecimal("3.000"), product.getQuantity());
        verify(customerOrderItemRepository).saveAll(anyList());
        verify(productRepository).saveAll(anyList());
        verify(cartItemRepository).deleteAllByBuyerUserId("buyer-1");
    }

    @Test
    void buyerOrderHistoryIncludesPaymentReferencesAndPurchasedQuantities() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentAttemptId(700L)
                .status(OrderStatus.PLACED)
                .paymentStatus(PaymentStatus.PAID)
                .totalAmount(new BigDecimal("40.00"))
                .build();
        CustomerOrderItem item = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .productName("Tomato")
                .unit("kg")
                .quantity(new BigDecimal("2.000"))
                .unitPrice(new BigDecimal("20.00"))
                .lineTotal(new BigDecimal("40.00"))
                .build();
        PaymentAttempt attempt = PaymentAttempt.builder()
                .id(700L)
                .buyerUserId("buyer-1")
                .razorpayOrderId("order_test_123")
                .razorpayPaymentId("pay_test_456")
                .build();
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer()));
        when(customerOrderRepository.findAllByBuyerUserIdOrderByCreatedAtDesc("buyer-1"))
                .thenReturn(List.of(order));
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L)).thenReturn(List.of(item));
        when(paymentAttemptRepository.findById(700L)).thenReturn(Optional.of(attempt));

        var response = customerOrderService.getBuyerOrders("buyer-1").get(0);

        assertEquals(900L, response.orderId());
        assertEquals("buyer-1", response.buyerUserId());
        assertEquals("farmer-2", response.sellerUserId());
        assertEquals(700L, response.paymentAttemptId());
        assertEquals("order_test_123", response.razorpayOrderId());
        assertEquals("pay_test_456", response.razorpayPaymentId());
        assertEquals(12L, response.items().get(0).productId());
        assertEquals(new BigDecimal("2.000"), response.items().get(0).quantity());
    }

    @Test
    void checkoutRejectsInsufficientStockWithoutCreatingOrderOrClearingCart() {
        CartItem cartItem = CartItem.builder()
                .buyerUserId("buyer-1")
                .productId(12L)
                .quantity(new BigDecimal("2.000"))
                .build();
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer()));
        when(cartItemRepository.findAllByBuyerUserIdForUpdate("buyer-1")).thenReturn(List.of(cartItem));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L)))
                .thenReturn(List.of(product(12L, "farmer-2", "1.000")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> customerOrderService.reserveCheckout("buyer-1"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(customerOrderRepository, never()).save(any());
        verify(cartItemRepository, never()).deleteAllByBuyerUserId("buyer-1");
        verify(paymentAttemptRepository, never()).save(any(PaymentAttempt.class));
    }

    @Test
    void onlyOneBuyerCanReserveTheLastUnit() {
        CartItem cartItem = CartItem.builder()
                .buyerUserId("buyer-1")
                .productId(12L)
                .quantity(new BigDecimal("1.000"))
                .build();
        Product product = product(12L, "farmer-2", "1.000");
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer()));
        when(cartItemRepository.findAllByBuyerUserIdForUpdate("buyer-1")).thenReturn(List.of(cartItem));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L))).thenReturn(List.of(product));
        when(paymentAttemptRepository.save(any(PaymentAttempt.class))).thenAnswer(invocation -> {
            PaymentAttempt attempt = invocation.getArgument(0);
            attempt.setId(701L);
            return attempt;
        });
        when(customerOrderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            order.setId(901L);
            return order;
        });

        customerOrderService.reserveCheckout("buyer-1");
        ResponseStatusException secondCheckout = assertThrows(ResponseStatusException.class,
                () -> customerOrderService.reserveCheckout("buyer-1"));

        assertEquals(new BigDecimal("0.000"), product.getQuantity());
        assertEquals(HttpStatus.CONFLICT, secondCheckout.getStatusCode());
        verify(paymentAttemptRepository, times(1)).save(any(PaymentAttempt.class));
        verify(customerOrderRepository, times(1)).save(any(CustomerOrder.class));
    }

    @Test
    void expiryReleasesReservedStockAndRestoresCart() {
        PaymentAttempt attempt = PaymentAttempt.builder()
                .id(700L)
                .buyerUserId("buyer-1")
                .status(PaymentAttemptStatus.PENDING)
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .build();
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentAttemptId(700L)
                .paymentStatus(PaymentStatus.PENDING)
                .status(OrderStatus.PLACED)
                .build();
        CustomerOrderItem item = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .quantity(new BigDecimal("1.000"))
                .build();
        Product product = product(12L, "farmer-2", "0.000");
        when(paymentAttemptRepository.findByIdForUpdate(700L)).thenReturn(Optional.of(attempt));
        when(customerOrderRepository.findAllByPaymentAttemptIdOrderByIdAsc(700L)).thenReturn(List.of(order));
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L)).thenReturn(List.of(item));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L))).thenReturn(List.of(product));
        when(cartItemRepository.findByBuyerUserIdAndProductIdForUpdate("buyer-1", 12L)).thenReturn(Optional.empty());

        customerOrderService.expirePaymentAttempt(700L);

        assertEquals(PaymentAttemptStatus.EXPIRED, attempt.getStatus());
        assertEquals(PaymentStatus.EXPIRED, order.getPaymentStatus());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(new BigDecimal("1.000"), product.getQuantity());
        verify(cartItemRepository).save(any());
    }

    @Test
    void sellerCannotConfirmAnUnpaidRazorpayOrder() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentAttemptId(700L)
                .paymentStatus(PaymentStatus.PENDING)
                .status(OrderStatus.PLACED)
                .build();
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(
                AppUser.builder().userId("farmer-2").role(Roles.FARMER).isActive(true).build()));
        when(customerOrderRepository.findByIdAndSellerUserIdForUpdate(900L, "farmer-2"))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> customerOrderService.updateSellerStatus("farmer-2", 900L, OrderStatus.CONFIRMED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(customerOrderRepository, never()).save(any());
    }

    @Test
    void confirmingSellerOrderRecordsDateAndTimeOnEveryOrderItem() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentStatus(PaymentStatus.PENDING_MANUAL)
                .status(OrderStatus.PLACED)
                .build();
        CustomerOrderItem item = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .productName("Tomato")
                .unit("kg")
                .quantity(new BigDecimal("1.000"))
                .unitPrice(new BigDecimal("20.00"))
                .lineTotal(new BigDecimal("20.00"))
                .build();
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(
                AppUser.builder().userId("farmer-2").role(Roles.FARMER).isActive(true).build()));
        when(customerOrderRepository.findByIdAndSellerUserIdForUpdate(900L, "farmer-2"))
                .thenReturn(Optional.of(order));
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L)).thenReturn(List.of(item));
        when(customerOrderRepository.save(order)).thenReturn(order);
        LocalDateTime beforeConfirmation = LocalDateTime.now();

        var response = customerOrderService.updateSellerStatus("farmer-2", 900L, OrderStatus.CONFIRMED);

        LocalDateTime recordedAt = item.getConfirmedDate().atTime(item.getConfirmedTime());
        assertFalse(recordedAt.isBefore(beforeConfirmation));
        assertFalse(recordedAt.isAfter(LocalDateTime.now()));
        assertNotNull(response.items().get(0).confirmedDate());
        assertNotNull(response.items().get(0).confirmedTime());
        verify(customerOrderItemRepository).saveAll(List.of(item));
    }

    @Test
    void buyerCanCancelPlacedOrderAndStockIsRestored() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .status(OrderStatus.PLACED)
                .paymentStatus(PaymentStatus.PENDING_MANUAL)
                .totalAmount(new BigDecimal("40.00"))
                .build();
        CustomerOrderItem orderItem = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .productName("Tomato")
                .unit("kg")
                .quantity(new BigDecimal("2.000"))
                .unitPrice(new BigDecimal("20.00"))
                .lineTotal(new BigDecimal("40.00"))
                .build();
        Product product = product(12L, "farmer-2", "3.000");
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer()));
        when(customerOrderRepository.findByIdAndBuyerUserIdForUpdate(900L, "buyer-1"))
                .thenReturn(Optional.of(order));
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L)).thenReturn(List.of(orderItem));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L))).thenReturn(List.of(product));
        when(customerOrderRepository.save(order)).thenReturn(order);

        var response = customerOrderService.cancelOrder("buyer-1", 900L);

        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(new BigDecimal("5.000"), product.getQuantity());
        verify(productRepository).saveAll(any(Iterable.class));
    }

    @Test
    void sellerCannotSkipOrderStatusSteps() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .status(OrderStatus.PLACED)
                .build();
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(
                AppUser.builder().userId("farmer-2").role(Roles.FARMER).isActive(true).build()));
        when(customerOrderRepository.findByIdAndSellerUserIdForUpdate(900L, "farmer-2"))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> customerOrderService.updateSellerStatus("farmer-2", 900L, OrderStatus.SHIPPED));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(customerOrderRepository, never()).save(any());
    }

    @Test
    void sellerCanCancelPlacedOrderAndRestockProduct() {
        CustomerOrder order = CustomerOrder.builder()
                .id(900L)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .status(OrderStatus.PLACED)
                .build();
        CustomerOrderItem orderItem = CustomerOrderItem.builder()
                .orderId(900L)
                .productId(12L)
                .productName("Tomato")
                .unit("kg")
                .quantity(new BigDecimal("2.000"))
                .unitPrice(new BigDecimal("20.00"))
                .lineTotal(new BigDecimal("40.00"))
                .build();
        Product product = product(12L, "farmer-2", "3.000");
        when(appUserRepository.findById("farmer-2")).thenReturn(Optional.of(
                AppUser.builder().userId("farmer-2").role(Roles.FARMER).isActive(true).build()));
        when(customerOrderRepository.findByIdAndSellerUserIdForUpdate(900L, "farmer-2"))
                .thenReturn(Optional.of(order));
        when(customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(900L)).thenReturn(List.of(orderItem));
        when(productRepository.findAllByIdInOrderByIdForUpdate(List.of(12L))).thenReturn(List.of(product));
        when(customerOrderRepository.save(order)).thenReturn(order);

        var response = customerOrderService.updateSellerStatus("farmer-2", 900L, OrderStatus.CANCELLED);

        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(new BigDecimal("5.000"), product.getQuantity());
        verify(productRepository).saveAll(any(Iterable.class));
    }

    private CustomerOrder orderWithPaymentStatus(Long orderId, PaymentStatus paymentStatus) {
        return CustomerOrder.builder()
                .id(orderId)
                .buyerUserId("buyer-1")
                .sellerUserId("farmer-2")
                .paymentStatus(paymentStatus)
                .totalAmount(new BigDecimal("25.00"))
                .build();
    }

    private AppUser buyer() {
        return AppUser.builder()
                .userId("buyer-1")
                .role(Roles.USER)
                .isActive(true)
                .address(Address.builder()
                        .line1("12 Main Road")
                        .line2("Apartment 4")
                        .city("Pune")
                        .state("Maharashtra")
                        .pincode("411001")
                        .build())
                .build();
    }

    private Product product(Long id, String ownerUserId, String quantity) {
        return Product.builder()
                .id(id)
                .ownerUserId(ownerUserId)
                .name("Tomato")
                .price(new BigDecimal("20.00"))
                .quantity(new BigDecimal(quantity))
                .unit("kg")
                .build();
    }
}