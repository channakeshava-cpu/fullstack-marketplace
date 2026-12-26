package com.example.ecommerce.service;

import com.example.ecommerce.dto.CreateOrderRequest;
import com.example.ecommerce.dto.OrderResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.exception.InsufficientStockException;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import com.example.ecommerce.exception.OrderNotFoundException;
import com.example.ecommerce.specification.OrderSpecification;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final EntityManager entityManager;

    public OrderService(
            OrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            EntityManager entityManager){

        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request){

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Authenticated user not found"));

        Set<Long> productIds = new HashSet<>();

         for(CreateOrderRequest.OrderItemRequest item : request.items()){
             if(!productIds.add(item.productId())){
                 throw new IllegalArgumentException(
                         "Duplicate product ID: " + item.productId());
             }
         }

         Order order = new Order(user,BigDecimal.ZERO,"PLACED");

         BigDecimal totalAmount = BigDecimal.ZERO;

         // 4. Process each requested product
         for(CreateOrderRequest.OrderItemRequest itemRequest
                   : request.items()){

             Product product = productRepository
                     .findById(itemRequest.productId())
                     .orElseThrow(() ->
                             new IllegalArgumentException(
                                     "Product not found: "
                                     + itemRequest.productId()));

             if(!Boolean.TRUE.equals(product.getActive())){
                 throw new IllegalArgumentException(
                         "Product is inactive: " + product.getName());
             }

             int quantity = itemRequest.quantity();

             if(product.getStockQuantity() < quantity){
                 throw new InsufficientStockException(
                         "Insufficient stock for: " + product.getName());
             }

             // 5. Calculate item subtotal
             BigDecimal unitPrice = product.getPrice();

             BigDecimal subtotal = unitPrice.multiply(
                     BigDecimal.valueOf(quantity));

             totalAmount = totalAmount.add(subtotal);

             //6. Deduct inventory
             product.setStockQuantity(
                     product.getStockQuantity() - quantity);

             // 7. create order item
             OrderItem orderItem = new OrderItem(
                     product,
                     quantity,
                     unitPrice
             );

             order.addItem(orderItem);
         }

         //8. Set final order amount
       order.setTotalAmount(totalAmount);

         //9. Save order and its items
        Order savedOrder = orderRepository.saveAndFlush(order);

         //Load the database-generated created_at value.
        entityManager.refresh(savedOrder);

        //10. Build response
        List<OrderResponse.OrderItemResponse> responseItems = new ArrayList<>();

        for(OrderItem item : savedOrder.getItems()){

            BigDecimal subtotal = item.getUnitPrice().multiply(
                    BigDecimal.valueOf(item.getQuantity()));

            responseItems.add(
                    new OrderResponse.OrderItemResponse(
                            item.getProduct().getId(),
                            item.getProduct().getName(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            subtotal
                    )
            );
        }

        return new OrderResponse(
                savedOrder.getId(),
                savedOrder.getUser().getId(),
                savedOrder.getTotalAmount(),
                savedOrder.getStatus(),
                savedOrder.getCreatedAt(),
                responseItems
        );
    }


    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found: " + orderId));

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin &&
                !order.getUser().getEmail().equals(authentication.getName())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have permission to access this order");
        }

        return mapToOrderResponse(order);
    }


    private OrderResponse mapToOrderResponse(Order order){

        List<OrderResponse.OrderItemResponse> responseItems =
                new ArrayList<>();

        for(OrderItem item : order.getItems()){

            BigDecimal subtotal = item.getUnitPrice().multiply(
                    BigDecimal.valueOf(item.getQuantity()));

            responseItems.add(
                    new OrderResponse.OrderItemResponse(
                            item.getProduct().getId(),
                            item.getProduct().getName(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            subtotal
                    )
            );
        }

        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                responseItems
        );
    }


    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUserId(Long userId) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        User currentUser = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Authenticated user not found"));

        if (!isAdmin && !currentUser.getId().equals(userId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have permission to access these orders");
        }

        if (!userRepository.existsById(userId)) {
            throw new IllegalArgumentException(
                    "User not found: " + userId);
        }

        List<Order> orders = orderRepository.findByUserId(userId);

        return orders.stream()
                .map(this::mapToOrderResponse)
                .toList();
    }



    @Transactional
    public OrderResponse cancelOrder(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found: " + orderId));

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        if (!isAdmin &&
                !order.getUser().getEmail().equals(authentication.getName())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You do not have permission to cancel this order");
        }

        // Validate and change order status
        order.cancel();

        // Restore stock for every order item
        for (OrderItem item : order.getItems()) {

            Product product = item.getProduct();

            product.setStockQuantity(
                    product.getStockQuantity() + item.getQuantity()
            );
        }

        return mapToOrderResponse(order);
    }


    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(
            int page,
            int size,
            String sortBy,
            String direction,
            String status
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Page number cannot be negative");
        }

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }

        List<String> allowedSortFields =
                List.of("id", "createdAt", "totalAmount", "status");

        if (!allowedSortFields.contains(sortBy)) {
            throw new IllegalArgumentException("Invalid sort field: " + sortBy);
        }

        Sort.Direction sortDirection;

        if ("asc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else {
            throw new IllegalArgumentException(
                    "Invalid sort direction. Use asc or desc");
        }

        if (status != null && !List.of(
                "PLACED",
                "SHIPPED",
                "DELIVERED",
                "CANCELLED"
        ).contains(status.toUpperCase())) {
            throw new IllegalArgumentException("Invalid order status: " + status);
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );

        Specification<Order> specification =
                status == null || status.isBlank()
                        ? Specification.unrestricted()
                        : OrderSpecification.hasStatus(status.toUpperCase());

        return orderRepository.findAll(specification, pageable)
                .map(this::mapToOrderResponse);
    }

    @Transactional
    public OrderResponse shipOrder(Long orderId){
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException("Order not found: "+orderId));

        order.ship();

        return mapToOrderResponse(order);
    }

    @Transactional
    public OrderResponse deliverOrder(Long orderId){
        Order order = orderRepository.findById(orderId)
                .orElseThrow(()->
                        new OrderNotFoundException("Order not dound: "+orderId));

        order.deliver();

        return mapToOrderResponse(order);
    }
}
