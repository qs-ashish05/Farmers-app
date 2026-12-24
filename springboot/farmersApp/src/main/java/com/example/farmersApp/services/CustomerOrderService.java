package com.example.farmersApp.services;

import com.example.farmersApp.dtos.CustomerOrderItemResponse;
import com.example.farmersApp.dtos.CustomerOrderResponse;
import com.example.farmersApp.dtos.FarmerSalesResponse;
import com.example.farmersApp.dtos.OrderLocationResponse;
import com.example.farmersApp.dtos.OrderPartyResponse;
import com.example.farmersApp.dtos.PaymentConfirmation;
import com.example.farmersApp.dtos.PaymentReservation;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class CustomerOrderService {

    private final AppUserRepository appUserRepository;
    private final ContactDetailsRepository contactDetailsRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository customerOrderRepository;
    private final CustomerOrderItemRepository customerOrderItemRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    @Value("${payments.reservation.minutes:10}")
    private long reservationMinutes = 10;

    public CustomerOrderService(
            AppUserRepository appUserRepository,
            ContactDetailsRepository contactDetailsRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            CustomerOrderRepository customerOrderRepository,
            CustomerOrderItemRepository customerOrderItemRepository,
            PaymentAttemptRepository paymentAttemptRepository) {
        this.appUserRepository = appUserRepository;
        this.contactDetailsRepository = contactDetailsRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.customerOrderRepository = customerOrderRepository;
        this.customerOrderItemRepository = customerOrderItemRepository;
        this.paymentAttemptRepository = paymentAttemptRepository;
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public PaymentReservation reserveCheckout(String buyerUserId) {
        AppUser buyer = requireUser(buyerUserId, Roles.USER);
        Address address = buyer.getAddress();
        if (address == null || isBlank(address.getLine1()) || isBlank(address.getCity())
                || isBlank(address.getState()) || isBlank(address.getPincode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A complete saved shipping address is required before checkout.");
        }

        List<CartItem> cartItems = cartItemRepository.findAllByBuyerUserIdForUpdate(buyerUserId);
        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The shopping cart is empty.");
        }
        List<Long> productIds = cartItems.stream().map(CartItem::getProductId).distinct().sorted().toList();
        List<Product> lockedProducts = productRepository.findAllByIdInOrderByIdForUpdate(productIds);
        Map<Long, Product> productsById = new LinkedHashMap<>();
        lockedProducts.forEach(product -> productsById.put(product.getId(), product));
        if (productsById.size() != productIds.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "One or more cart products are no longer available.");
        }

        Map<String, List<CartItem>> cartItemsBySeller = new LinkedHashMap<>();
        for (CartItem cartItem : cartItems) {
            Product product = productsById.get(cartItem.getProductId());
            if (buyerUserId.equals(product.getOwnerUserId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot order your own product.");
            }
            if (product.getQuantity().compareTo(cartItem.getQuantity()) < 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient stock for product " + product.getId() + ". Update the cart quantity and retry.");
            }
            cartItemsBySeller.computeIfAbsent(product.getOwnerUserId(), ignored -> new ArrayList<>()).add(cartItem);
        }

        BigDecimal checkoutTotal = BigDecimal.ZERO.setScale(2);
        for (CartItem cartItem : cartItems) {
            Product product = productsById.get(cartItem.getProductId());
            checkoutTotal = checkoutTotal.add(
                    product.getPrice().multiply(cartItem.getQuantity()).setScale(2, RoundingMode.HALF_UP));
        }
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(reservationMinutes);
        PaymentAttempt attempt = paymentAttemptRepository.save(PaymentAttempt.builder()
                .buyerUserId(buyerUserId)
                .status(PaymentAttemptStatus.INITIATING)
                .amount(checkoutTotal)
                .expiresAt(expiresAt)
                .build());

        List<CustomerOrder> orders = new ArrayList<>();
        for (Map.Entry<String, List<CartItem>> sellerCart : cartItemsBySeller.entrySet()) {
            BigDecimal orderTotal = BigDecimal.ZERO.setScale(2);
            List<CustomerOrderItem> orderItems = new ArrayList<>();
            for (CartItem cartItem : sellerCart.getValue()) {
                Product product = productsById.get(cartItem.getProductId());
                BigDecimal lineTotal = product.getPrice().multiply(cartItem.getQuantity()).setScale(2, RoundingMode.HALF_UP);
                orderTotal = orderTotal.add(lineTotal);
                orderItems.add(CustomerOrderItem.builder()
                        .productId(product.getId())
                        .productName(product.getName())
                        .unit(product.getUnit())
                        .quantity(cartItem.getQuantity())
                        .unitPrice(product.getPrice())
                        .lineTotal(lineTotal)
                        .build());
                product.setQuantity(product.getQuantity().subtract(cartItem.getQuantity()));
            }

            CustomerOrder order = customerOrderRepository.save(CustomerOrder.builder()
                    .buyerUserId(buyerUserId)
                    .sellerUserId(sellerCart.getKey())
                    .paymentAttemptId(attempt.getId())
                    .paymentStatus(PaymentStatus.PENDING)
                    .totalAmount(orderTotal)
                    .shippingLine1(address.getLine1())
                    .shippingLine2(address.getLine2())
                    .shippingCity(address.getCity())
                    .shippingState(address.getState())
                    .shippingPincode(address.getPincode())
                    .build());
            orderItems.forEach(item -> item.setOrderId(order.getId()));
            customerOrderItemRepository.saveAll(orderItems);
            orders.add(order);
        }

        productRepository.saveAll(lockedProducts);
        cartItemRepository.deleteAllByBuyerUserId(buyerUserId);
        return new PaymentReservation(attempt.getId(), checkoutTotal, expiresAt,
                orders.stream().map(this::toResponse).toList());
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void attachRazorpayOrder(Long attemptId, String buyerUserId, String razorpayOrderId) {
        PaymentAttempt attempt = paymentAttemptRepository.findByIdAndBuyerUserIdForUpdate(attemptId, buyerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment attempt not found."));
        if (attempt.getStatus() != PaymentAttemptStatus.INITIATING || attempt.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The payment reservation is no longer active.");
        }
        attempt.setRazorpayOrderId(razorpayOrderId);
        attempt.setStatus(PaymentAttemptStatus.PENDING);
        paymentAttemptRepository.save(attempt);
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public void validatePaymentAttempt(Long attemptId, String buyerUserId, String razorpayOrderId) {
        requireUser(buyerUserId, Roles.USER);
        PaymentAttempt attempt = paymentAttemptRepository.findById(attemptId)
                .filter(value -> buyerUserId.equals(value.getBuyerUserId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment attempt not found."));
        if (attempt.getStatus() != PaymentAttemptStatus.PENDING
                || !razorpayOrderId.equals(attempt.getRazorpayOrderId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment attempt is not pending for that Razorpay order.");
        }
        if (!attempt.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The payment reservation has expired.");
        }
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public PaymentConfirmation confirmPayment(
            Long attemptId,
            String buyerUserId,
            String razorpayOrderId,
            String razorpayPaymentId) {
        PaymentAttempt attempt = paymentAttemptRepository.findByIdAndBuyerUserIdForUpdate(attemptId, buyerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment attempt not found."));
        if (!razorpayOrderId.equals(attempt.getRazorpayOrderId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The Razorpay order does not match this checkout.");
        }
        if (attempt.getStatus() == PaymentAttemptStatus.PAID) {
            if (razorpayPaymentId.equals(attempt.getRazorpayPaymentId())) {
                return new PaymentConfirmation(true, "Payment is already confirmed.", getAttemptOrders(attemptId));
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A different payment has already been confirmed for this checkout.");
        }
        if (attempt.getStatus() != PaymentAttemptStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment attempt is no longer active.");
        }
        if (!attempt.getExpiresAt().isAfter(LocalDateTime.now())) {
            expireAttempt(attempt, PaymentAttemptStatus.EXPIRED, PaymentStatus.EXPIRED);
            return new PaymentConfirmation(false,
                    "Payment arrived after the stock reservation expired. Contact support with payment ID "
                            + razorpayPaymentId + " to arrange a refund.", List.of());
        }

        attempt.setStatus(PaymentAttemptStatus.PAID);
        attempt.setRazorpayPaymentId(razorpayPaymentId);
        paymentAttemptRepository.save(attempt);
        List<CustomerOrder> orders = customerOrderRepository.findAllByPaymentAttemptIdOrderByIdAsc(attemptId);
        orders.forEach(order -> order.setPaymentStatus(PaymentStatus.PAID));
        customerOrderRepository.saveAll(orders);
        return new PaymentConfirmation(true, "Payment verified and order confirmed.",
                orders.stream().map(this::toResponse).toList(), true);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void failPaymentInitiation(Long attemptId, String buyerUserId) {
        paymentAttemptRepository.findByIdAndBuyerUserIdForUpdate(attemptId, buyerUserId).ifPresent(attempt -> {
            if (attempt.getStatus() == PaymentAttemptStatus.INITIATING || attempt.getStatus() == PaymentAttemptStatus.PENDING) {
                expireAttempt(attempt, PaymentAttemptStatus.FAILED, PaymentStatus.FAILED);
            }
        });
    }

    public List<Long> findExpiredPaymentAttemptIds() {
        return paymentAttemptRepository.findAllByStatusInAndExpiresAtBefore(
                        List.of(PaymentAttemptStatus.INITIATING, PaymentAttemptStatus.PENDING), LocalDateTime.now())
                .stream().map(PaymentAttempt::getId).toList();
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void expirePaymentAttempt(Long attemptId) {
        paymentAttemptRepository.findByIdForUpdate(attemptId).ifPresent(attempt -> {
            if ((attempt.getStatus() == PaymentAttemptStatus.INITIATING || attempt.getStatus() == PaymentAttemptStatus.PENDING)
                    && !attempt.getExpiresAt().isAfter(LocalDateTime.now())) {
                expireAttempt(attempt, PaymentAttemptStatus.EXPIRED, PaymentStatus.EXPIRED);
            }
        });
    }

    private void expireAttempt(PaymentAttempt attempt, PaymentAttemptStatus attemptStatus, PaymentStatus orderPaymentStatus) {
        List<CustomerOrder> orders = customerOrderRepository.findAllByPaymentAttemptIdOrderByIdAsc(attempt.getId());
        List<CustomerOrderItem> allItems = orders.stream()
                .flatMap(order -> customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(order.getId()).stream())
                .toList();
        restoreStock(allItems);
        restoreCart(attempt.getBuyerUserId(), allItems);
        orders.forEach(order -> {
            order.setStatus(OrderStatus.CANCELLED);
            order.setPaymentStatus(orderPaymentStatus);
        });
        customerOrderRepository.saveAll(orders);
        attempt.setStatus(attemptStatus);
        paymentAttemptRepository.save(attempt);
    }

    private List<CustomerOrderResponse> getAttemptOrders(Long attemptId) {
        return customerOrderRepository.findAllByPaymentAttemptIdOrderByIdAsc(attemptId)
                .stream().map(this::toResponse).toList();
    }

    private void restoreCart(String buyerUserId, List<CustomerOrderItem> orderItems) {
        Map<Long, BigDecimal> quantitiesByProduct = new LinkedHashMap<>();
        orderItems.forEach(item -> quantitiesByProduct.merge(item.getProductId(), item.getQuantity(), BigDecimal::add));
        quantitiesByProduct.forEach((productId, quantity) -> {
            CartItem cartItem = cartItemRepository.findByBuyerUserIdAndProductIdForUpdate(buyerUserId, productId)
                    .orElseGet(() -> CartItem.builder().buyerUserId(buyerUserId).productId(productId).quantity(BigDecimal.ZERO).build());
            cartItem.setQuantity(cartItem.getQuantity().add(quantity));
            cartItemRepository.save(cartItem);
        });
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<CustomerOrderResponse> getBuyerOrders(String buyerUserId) {
        requireUser(buyerUserId, Roles.USER);
        return customerOrderRepository.findAllByBuyerUserIdOrderByCreatedAtDesc(buyerUserId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<CustomerOrderResponse> getSellerOrders(String sellerUserId) {
        requireSeller(sellerUserId);
        return customerOrderRepository.findAllBySellerUserIdOrderByCreatedAtDesc(sellerUserId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<FarmerSalesResponse> getFarmerSales(String authenticatedUserId, String farmerUserId) {
        if (!Objects.equals(authenticatedUserId, farmerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own farmer sales.");
        }
        AppUser farmer = requireUser(farmerUserId, Roles.FARMER);
        List<CustomerOrder> orders = customerOrderRepository.findAllBySellerUserIdOrderByCreatedAtDesc(farmerUserId)
                .stream()
                .filter(order -> order.getPaymentStatus() == PaymentStatus.PAID)
                .toList();
        if (orders.isEmpty()) {
            return List.of();
        }

        List<String> buyerUserIds = orders.stream()
                .map(CustomerOrder::getBuyerUserId)
                .distinct()
                .toList();
        Map<String, AppUser> usersById = new LinkedHashMap<>();
        usersById.put(farmerUserId, farmer);
        appUserRepository.findAllById(buyerUserIds).forEach(user -> usersById.put(user.getUserId(), user));

        Collection<String> partyUserIds = new LinkedHashSet<>();
        partyUserIds.add(farmerUserId);
        partyUserIds.addAll(buyerUserIds);
        Map<String, ContactDetails> contactsByUserId = new LinkedHashMap<>();
        contactDetailsRepository.findAllById(partyUserIds)
                .forEach(contact -> contactsByUserId.put(contact.getUserId(), contact));

        List<Long> orderIds = orders.stream().map(CustomerOrder::getId).toList();
        Map<Long, List<CustomerOrderItem>> itemsByOrderId = new LinkedHashMap<>();
        customerOrderItemRepository.findAllByOrderIdInOrderByOrderIdAscIdAsc(orderIds)
                .forEach(item -> itemsByOrderId.computeIfAbsent(item.getOrderId(), ignored -> new ArrayList<>()).add(item));

        List<Long> paymentAttemptIds = orders.stream()
                .map(CustomerOrder::getPaymentAttemptId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, PaymentAttempt> paymentAttemptsById = new LinkedHashMap<>();
        if (!paymentAttemptIds.isEmpty()) {
            paymentAttemptRepository.findAllById(paymentAttemptIds)
                    .forEach(attempt -> paymentAttemptsById.put(attempt.getId(), attempt));
        }

        return orders.stream().map(order -> {
            AppUser buyer = usersById.get(order.getBuyerUserId());
            PaymentAttempt attempt = paymentAttemptsById.get(order.getPaymentAttemptId());
            List<CustomerOrderItemResponse> items = itemsByOrderId
                    .getOrDefault(order.getId(), List.of()).stream()
                    .map(item -> new CustomerOrderItemResponse(
                            item.getProductId(), item.getProductName(), item.getUnit(), item.getQuantity(),
                            item.getUnitPrice(), item.getLineTotal(), item.getConfirmedDate(), item.getConfirmedTime()))
                    .toList();
            return new FarmerSalesResponse(
                    order.getId(),
                    toParty(farmer, farmerUserId, contactsByUserId),
                    toParty(buyer, order.getBuyerUserId(), contactsByUserId),
                    toLocation(farmer.getAddress()),
                    new OrderLocationResponse(order.getShippingLine1(), order.getShippingLine2(),
                            order.getShippingCity(), order.getShippingState(), order.getShippingPincode()),
                    order.getTotalAmount(),
                    attempt == null ? null : attempt.getAmount(),
                    order.getStatus(),
                    order.getPaymentStatus(),
                    order.getPaymentAttemptId(),
                    attempt == null ? null : attempt.getRazorpayOrderId(),
                    attempt == null ? null : attempt.getRazorpayPaymentId(),
                    items,
                    order.getCreatedAt());
        }).toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public CustomerOrderResponse getOrder(String userId, Long orderId) {
        AppUser user = requireActiveUser(userId);
        Optional<CustomerOrder> order = user.getRole() == Roles.USER
                ? customerOrderRepository.findByIdAndBuyerUserId(orderId, userId)
                        .or(() -> customerOrderRepository.findByIdAndSellerUserId(orderId, userId))
                : user.getRole() == Roles.FARMER
                ? customerOrderRepository.findByIdAndSellerUserId(orderId, userId)
                : Optional.empty();
        return order.map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public CustomerOrderResponse cancelOrder(String buyerUserId, Long orderId) {
        requireUser(buyerUserId, Roles.USER);
        CustomerOrder order = customerOrderRepository.findByIdAndBuyerUserIdForUpdate(orderId, buyerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (order.getStatus() != OrderStatus.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only orders that are still placed can be cancelled.");
        }
        if (order.getPaymentAttemptId() != null || order.getPaymentStatus() != PaymentStatus.PENDING_MANUAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A Razorpay checkout cannot be cancelled while its payment order is active. Paid orders require support for refunds.");
        }
        restoreStock(orderId);
        order.setStatus(OrderStatus.CANCELLED);
        customerOrderRepository.save(order);
        return toResponse(order);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public CustomerOrderResponse updateSellerStatus(String sellerUserId, Long orderId, OrderStatus nextStatus) {
        requireSeller(sellerUserId);
        if (nextStatus == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An order status is required.");
        }
        CustomerOrder order = customerOrderRepository.findByIdAndSellerUserIdForUpdate(orderId, sellerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (nextStatus == OrderStatus.CONFIRMED
                && order.getPaymentStatus() != PaymentStatus.PAID
                && order.getPaymentStatus() != PaymentStatus.PENDING_MANUAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The order cannot be fulfilled until payment is confirmed.");
        }
        if (nextStatus == OrderStatus.CANCELLED
                && (order.getPaymentAttemptId() != null || order.getPaymentStatus() == PaymentStatus.PAID)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Payment orders cannot be cancelled here; paid orders require support for refunds.");
        }
        boolean validTransition = switch (order.getStatus()) {
            case PLACED -> nextStatus == OrderStatus.CONFIRMED || nextStatus == OrderStatus.CANCELLED;
            case CONFIRMED -> nextStatus == OrderStatus.PROCESSING;
            case PROCESSING -> nextStatus == OrderStatus.SHIPPED;
            case SHIPPED -> nextStatus == OrderStatus.DELIVERED;
            default -> false;
        };
        if (!validTransition) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The requested order status transition is not allowed.");
        }
        if (nextStatus == OrderStatus.CANCELLED) {
            restoreStock(orderId);
        }
        if (nextStatus == OrderStatus.CONFIRMED) {
            LocalDateTime confirmedAt = LocalDateTime.now();
            List<CustomerOrderItem> items = customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(orderId);
            items.forEach(item -> {
                item.setConfirmedDate(confirmedAt.toLocalDate());
                item.setConfirmedTime(confirmedAt.toLocalTime());
            });
            customerOrderItemRepository.saveAll(items);
        }
        order.setStatus(nextStatus);
        return toResponse(customerOrderRepository.save(order));
    }

    private void restoreStock(Long orderId) {
        List<CustomerOrderItem> orderItems = customerOrderItemRepository.findAllByOrderIdOrderByIdAsc(orderId);
        restoreStock(orderItems);
    }

    private void restoreStock(List<CustomerOrderItem> orderItems) {
        List<Long> productIds = orderItems.stream().map(CustomerOrderItem::getProductId).distinct().sorted().toList();
        Map<Long, Product> productsById = productRepository.findAllByIdInOrderByIdForUpdate(productIds).stream()
                .collect(LinkedHashMap::new, (products, product) -> products.put(product.getId(), product), Map::putAll);
        if (productsById.size() != productIds.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order stock could not be restored; contact support.");
        }
        orderItems.forEach(item -> {
            Product product = productsById.get(item.getProductId());
            product.setQuantity(product.getQuantity().add(item.getQuantity()));
        });
        productRepository.saveAll(productsById.values());
    }

    private AppUser requireUser(String userId, Roles role) {
        AppUser user = requireActiveUser(userId);
        if (user.getRole() != role) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    role == Roles.USER ? "Only active User accounts can place orders." : "Only farmers can manage seller orders.");
        }
        return user;
    }

    private AppUser requireSeller(String userId) {
        AppUser seller = requireActiveUser(userId);
        if (seller.getRole() != Roles.FARMER && seller.getRole() != Roles.USER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active product sellers can manage seller orders.");
        }
        return seller;
    }

    private AppUser requireActiveUser(String userId) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "An approved account is required."));
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An active account is required.");
        }
        return user;
    }

    private CustomerOrderResponse toResponse(CustomerOrder order) {
        List<CustomerOrderItemResponse> items = customerOrderItemRepository
                .findAllByOrderIdOrderByIdAsc(order.getId()).stream()
                .map(item -> new CustomerOrderItemResponse(
                        item.getProductId(), item.getProductName(), item.getUnit(), item.getQuantity(),
                        item.getUnitPrice(), item.getLineTotal(), item.getConfirmedDate(), item.getConfirmedTime()))
                .toList();
        PaymentAttempt paymentAttempt = order.getPaymentAttemptId() == null
                ? null
                : paymentAttemptRepository.findById(order.getPaymentAttemptId()).orElse(null);
        return new CustomerOrderResponse(
                order.getId(), order.getBuyerUserId(), order.getSellerUserId(), order.getPaymentAttemptId(),
                paymentAttempt == null ? null : paymentAttempt.getRazorpayOrderId(),
                paymentAttempt == null ? null : paymentAttempt.getRazorpayPaymentId(), order.getStatus(),
                order.getPaymentStatus(), order.getTotalAmount(), order.getShippingLine1(), order.getShippingLine2(),
                order.getShippingCity(), order.getShippingState(), order.getShippingPincode(), items, order.getCreatedAt());
    }

    private OrderPartyResponse toParty(
            AppUser user,
            String userId,
            Map<String, ContactDetails> contactsByUserId) {
        ContactDetails contact = contactsByUserId.get(userId);
        return new OrderPartyResponse(
                userId,
                user == null ? null : user.getFullName(),
                contact == null ? null : contact.getEmailId(),
                contact == null ? null : contact.getPhoneNumber());
    }

    private OrderLocationResponse toLocation(Address address) {
        if (address == null) {
            return null;
        }
        return new OrderLocationResponse(
                address.getLine1(), address.getLine2(), address.getCity(), address.getState(), address.getPincode());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}