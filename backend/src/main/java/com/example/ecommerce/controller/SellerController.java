package com.example.ecommerce.controller;

import com.example.ecommerce.dto.SellerApplicationResponse;
import com.example.ecommerce.dto.SellerRegistrationRequest;
import com.example.ecommerce.dto.SellerResponse;
import com.example.ecommerce.service.SellerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/seller")
public class SellerController {

    private final SellerService sellerService;

    public SellerController(SellerService sellerService){
        this.sellerService = sellerService;
    }

    @PostMapping("/register")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<SellerResponse> registerSeller(
            @Valid @RequestBody SellerRegistrationRequest request
    ){
        SellerResponse response = sellerService.registerSeller(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/test")
    @PreAuthorize("hasRole('SELLER')")
    public String sellerTest(){
        return "Welcome Seller! Access granted.";
    }

    @GetMapping("/admin/applications/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SellerApplicationResponse>> getPendingApplications(){

        List<SellerApplicationResponse> applications =
                sellerService.getPendingApplications();

        return ResponseEntity.ok(applications);
    }

    @PutMapping("/admin/applications/{sellerId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SellerResponse> approveSeller(
            @PathVariable Long sellerId
    ){
        SellerResponse response = sellerService.approveSeller(sellerId);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/admin/applications/{sellerId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SellerResponse> rejectedSeller(
            @PathVariable Long sellerId
    ){
        SellerResponse response = sellerService.rejectSeller(sellerId);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/admin/applications/{sellerId}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SellerResponse> suspendSeller(
            @PathVariable Long sellerId
    ){
        SellerResponse response = sellerService.suspendSeller(sellerId);

        return ResponseEntity.ok(response);
    }
}
