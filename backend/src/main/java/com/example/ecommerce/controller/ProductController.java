package com.example.ecommerce.controller;

import com.example.ecommerce.dto.ProductRequest;
import com.example.ecommerce.dto.ProductResponse;
import com.example.ecommerce.dto.PurchaseRequest;
import com.example.ecommerce.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;


@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService){
        this.productService = productService;
    }



    @GetMapping("/{id}")
    public ProductResponse getProductById(@PathVariable Long id){
        return productService.getProductById(id);

    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(
            @Valid @RequestBody ProductRequest request){
        return productService.createProduct(request);
    }

    @PutMapping("/{id}")
    public ProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request){
        return productService.updateProduct(id,request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id){
        productService.deleteProduct(id);
    }

    @GetMapping
    public Page<ProductResponse> getAllProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {

        if(page<0){
            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if(size<1 || size > 100){
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        Set<String> allowedFields = Set.of(
                "id" , "name", "price",
                "stockQuantity","createdAt","updatedAt"
        );

        if(!allowedFields.contains(sortBy)){
            throw new IllegalArgumentException(
                    "Invalid sort field: " + sortBy
            );
        }

        if(!direction.equalsIgnoreCase("asc")
        && !direction.equalsIgnoreCase("desc")){
            throw new IllegalArgumentException(
                    "Direction must be asc or desc"
            );
        }

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page, size, sort);

        return productService.getAllProducts(pageable);
    }

    @GetMapping("/search")
    public Page<ProductResponse> searchProducts(
            @RequestParam String keyword,
            @RequestParam(defaultValue ="0") int page,
            @RequestParam(defaultValue="10") int size,
            @RequestParam(defaultValue="id") String sortBy,
            @RequestParam(defaultValue="ase") String direction){

        if(page < 0){
            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if(size < 1 || size > 100){
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                :Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page,size,sort);

        return productService.searchProducts(keyword,pageable);
    }

    @GetMapping("/filter")
    public Page<ProductResponse> filterProductsByPrice(
            @RequestParam BigDecimal minPrice,
            @RequestParam BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "price") String sortBy,
            @RequestParam(defaultValue = "asc") String direction){

        if(minPrice.compareTo(BigDecimal.ZERO) < 0
        || maxPrice.compareTo(BigDecimal.ZERO) < 0){
            throw new IllegalArgumentException(
                    "Prices cannot be negative"
            );
        }

        if(minPrice.compareTo(maxPrice) > 0){
            throw new IllegalArgumentException(
                    "Minimum price cannot exceed maximum price"
            );
        }

        if(page < 0){
            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if(size < 1 || size>100){
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page,size,sort);

        return productService.filterProductsByPrice(
                minPrice,maxPrice,pageable
        );

    }

    @GetMapping("/search/filter")
    public Page<ProductResponse> searchAndFilterProducts(
            @RequestParam String keyword,
            @RequestParam BigDecimal minPrice,
            @RequestParam BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue ="10") int size,
            @RequestParam(defaultValue = "price") String sortBy,
            @RequestParam(defaultValue="asc") String direction){

        if(minPrice.compareTo(BigDecimal.ZERO) < 0
        || maxPrice.compareTo(BigDecimal.ZERO)<0){
            throw new IllegalArgumentException(
                    "Prices cannot be negative"
            );
        }

        if(minPrice.compareTo(maxPrice)>0){
            throw new IllegalArgumentException(
                    "Minimum price cannot exceed maximum price"

            );
        }

        if(page<0){
            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if(size<1 || size > 100){
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100"
            );
        }

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page,size,sort);

        return productService.searchAndFilterProducts(
                keyword,minPrice,maxPrice,pageable
        );
    }

    @GetMapping("/status")
    public Page<ProductResponse> filterProductsByStatus(
            @RequestParam Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction){

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page,size,sort);

        return productService.filterProductsByActive(active,pageable);
    }

    @GetMapping("/advanced-search")
    public Page<ProductResponse> advancedSearch(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required=false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue ="0") int page,
            @RequestParam(defaultValue="10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue="asc") String direction){

        if((minPrice == null) != (maxPrice==null)){
            throw new IllegalArgumentException(
                    "Both minPrice and maxPrice must be provided together");
        }

        if(minPrice !=null && (minPrice.compareTo(BigDecimal.ZERO)< 0
                || maxPrice.compareTo(BigDecimal.ZERO)<0
                || minPrice.compareTo(maxPrice)>0)){
            throw new IllegalArgumentException("Invalid price range");
        }

        if(page < 0 || size<1 || size > 100){
            throw new IllegalArgumentException("Invalid pagination parameters");
        }

        if(!List.of("id","name","price","stockQuantity","createdAt","updatedAt").contains(sortBy)){
            throw new IllegalArgumentException("Invalid sort field");
        }
        if(!direction.equalsIgnoreCase("asc")
         && !direction.equalsIgnoreCase("desc")){
            throw new IllegalArgumentException("Direction must be asc or desc");
        }

        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page,size,sort);

        return productService.filterProducts(
                keyword,minPrice,maxPrice,active,pageable);
    }

    @PostMapping("/{id}/purchase")
    public ResponseEntity<ProductResponse> purchaseStock(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseRequest request){

        ProductResponse response = productService.purchaseStock(
                id,
                request.getQuantity()
        );

        return ResponseEntity.ok(response);
    }




}
