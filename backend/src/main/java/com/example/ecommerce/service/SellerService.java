package com.example.ecommerce.service;

import com.example.ecommerce.dto.SellerApplicationResponse;
import com.example.ecommerce.dto.SellerRegistrationRequest;
import com.example.ecommerce.dto.SellerResponse;
import com.example.ecommerce.entity.Role;
import com.example.ecommerce.entity.Seller;
import com.example.ecommerce.entity.SellerStatus;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.repository.RoleRepository;
import com.example.ecommerce.repository.SellerRepository;
import com.example.ecommerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SellerService {

    private final SellerRepository sellerRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final RoleRepository roleRepository;

    public SellerService(
            SellerRepository sellerRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            EntityManager entityManager
    ){
        this.sellerRepository = sellerRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public SellerResponse registerSeller(SellerRegistrationRequest request){

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if(sellerRepository.findByUserId(user.getId()).isPresent()){
            throw new IllegalStateException(
                    "You already have a seller profile");
        }

        String storeName = request.storeName().trim();

        if(sellerRepository.existsByStoreName(storeName)){
            throw new IllegalArgumentException(
                    "Store name is already taken");
        }

        Seller seller = new Seller(user,storeName);

        Seller savedSeller = sellerRepository.saveAndFlush(seller);

        entityManager.refresh(savedSeller);

        return new SellerResponse(
                savedSeller.getId(),
                user.getId(),
                savedSeller.getStoreName(),
                savedSeller.getStatus(),
                savedSeller.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<SellerApplicationResponse> getPendingApplications(){

        return sellerRepository
                .findByStatusOrderByCreatedAtAsc(SellerStatus.PENDING)
                .stream()
                .map(seller -> new SellerApplicationResponse(
                        seller.getId(),
                        seller.getUser().getId(),
                        seller.getUser().getName(),
                        seller.getUser().getEmail(),
                        seller.getStoreName(),
                        seller.getStatus(),
                        seller.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public SellerResponse approveSeller(Long sellerId){

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Seller application not found"));

        if(seller.getStatus() !=SellerStatus.PENDING){
            throw new IllegalStateException(
                    "Only pending seller applications can be approved");
        }

        User user = seller.getUser();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow(() ->
                        new IllegalStateException("SELLER role not found"));

        seller.setStatus(SellerStatus.APPROVED);

        user.addRole(sellerRole);

        sellerRepository.saveAndFlush(seller);

        return new SellerResponse(
                seller.getId(),
                user.getId(),
                seller.getStoreName(),
                seller.getStatus(),
                seller.getCreatedAt()
        );
    }

    @Transactional
    public SellerResponse rejectSeller(Long sellerId){

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(()->
                        new IllegalArgumentException(
                                "Seller application not found"));

        if(seller.getStatus() != SellerStatus.PENDING){
            throw new IllegalStateException(
                    "Only pending seller applications can be rejected");
        }

        seller.setStatus(SellerStatus.REJECTED);

        Seller savedSeller = sellerRepository.saveAndFlush(seller);

        return new SellerResponse(
                savedSeller.getId(),
                savedSeller.getUser().getId(),
                savedSeller.getStoreName(),
                savedSeller.getStatus(),
                savedSeller.getCreatedAt()
        );

    }

    @Transactional
    public SellerResponse suspendSeller(Long sellerId){

        Seller seller = sellerRepository.findById(sellerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Seller not found"));

        if(seller.getStatus()!= SellerStatus.APPROVED){
            throw new IllegalStateException(
                    "Only approved sellers can be suspended");
        }

        User user = seller.getUser();

        Role sellerRole = roleRepository.findByName("SELLER")
                .orElseThrow(()->
                        new IllegalStateException("SELLER role not found"));

        seller.setStatus(SellerStatus.SUSPENDED);
        user.removeRole(sellerRole);

        sellerRepository.saveAndFlush(seller);

        return new SellerResponse(
                seller.getId(),
                user.getId(),
                seller.getStoreName(),
                seller.getStatus(),
                seller.getCreatedAt()
        );
    }
}
