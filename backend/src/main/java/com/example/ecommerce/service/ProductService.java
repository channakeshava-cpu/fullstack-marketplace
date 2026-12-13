package com.example.ecommerce.service;

import com.example.ecommerce.dto.ProductRequest;
import com.example.ecommerce.dto.ProductResponse;
import com.example.ecommerce.dto.ProductSummaryDTO;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.exception.ProductNotFoundException;
import com.example.ecommerce.projection.ProductSummary;
import com.example.ecommerce.repository.CategoryRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.specification.ProductSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class ProductService{

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository){

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }


    @Transactional(readOnly=true)
    public List<ProductResponse> getAllProducts(){
        return productRepository.findAll()
                .stream()
                .map(ProductResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id){
        Product product = findProductEntityById(id);
        return new ProductResponse(product);

    }

    public ProductResponse createProduct(ProductRequest request){

        Product product = new Product(
                request.getName(),
                request.getDescription(),
                request.getPrice(),
                request.getStockQuantity(),
                request.getActive()
        );

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Category not found with id: " + request.getCategoryId()
                ));

        product.setCategory(category);

        Product saveProduct = productRepository.save(product);

        return new ProductResponse(saveProduct);

    }

    public ProductResponse updateProduct(
            Long id,
            ProductRequest request
    ){
        Product product = findProductEntityById(id);

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStockQuantity(request.getStockQuantity());
        product.setActive(request.getActive());



        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Category not found with id: " + request.getCategoryId()
                ));

        product.setCategory(category);

        Product updatedProduct = productRepository.save(product);


        return new ProductResponse(updatedProduct);
    }

    public void deleteProduct(Long id){
        Product product = findProductEntityById(id);
        productRepository.delete(product);

    }

    public Product findProductEntityById(Long id){
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(
                        "Product not found with id: " + id
                ));
    }



    @Transactional(readOnly = true)
    public Page<ProductResponse> getAllProducts(Pageable pageable){
        return productRepository.findAllWithCategoryUsingEntityGraph(pageable)
                .map(ProductResponse::new);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> searchProducts(String keyword){
        return productRepository
                .findByNameContainingIgnoreCase(keyword)
                .stream()
                .map(ProductResponse::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            String keyword,
            Pageable pageable){
        return productRepository
                .findByNameContainingIgnoreCase(keyword,pageable)
                .map(ProductResponse::new);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> filterProductsByPrice(
                    BigDecimal minPrice,
                    BigDecimal maxPrice,
                    Pageable pageable){
        return productRepository
                .findByPriceBetween(minPrice,maxPrice,pageable)
                .map(ProductResponse::new);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchAndFilterProducts(
            String keyword,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable){
        return productRepository
                .findByNameContainingIgnoreCaseAndPriceBetween(
                        keyword,
                        minPrice,
                        maxPrice,
                        pageable
                )
                .map(ProductResponse::new);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> filterProductsByActive(
            Boolean active,
            Pageable pageable){
        return productRepository.findByActive(active,pageable)
                .map(ProductResponse::new);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> filterProducts(
            String keyword,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean active,
            Pageable pageable){
        Specification<Product> specification=
                ProductSpecifications.hasKeyword(keyword)
                        .and(ProductSpecifications.hasPriceBetween(minPrice,maxPrice))
                        .and(ProductSpecifications.hasActiveStatus(active));

        return productRepository.findAll(specification,pageable)
                .map(ProductResponse::new);
    }

    public ProductResponse purchaseStock(Long productId,Integer quantity){

        if(quantity == null || quantity < 1){
            throw new IllegalArgumentException("Quantity must be at least 1");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(()->
                        new ProductNotFoundException("Product not found with id: "+productId));

        if(product.getStockQuantity() < quantity){
            throw new IllegalArgumentException("Insufficient stock available");
        }

        product.setStockQuantity(product.getStockQuantity() - quantity);

        Product updatedProduct = productRepository.saveAndFlush(product);

        return new ProductResponse(updatedProduct);

    }

    @Transactional(readOnly = true)
    public Page<ProductSummary> getAllProductSummaries(Pageable pageable){
        return productRepository.findAllProductSummaries(pageable);
    }

    @Transactional(readOnly=true)
    public Page<ProductSummaryDTO> getAllProductSummaryDTOs(Pageable pageable){
        return productRepository.findAllProductSummaryDTOs(pageable);
    }

    @Transactional(readOnly = true)
    public <T> Page<T> getActiveProducts(
            Pageable pageable,
            Class<T> projectionType) {

        return productRepository.findByActiveTrue(
                pageable,
                projectionType
        );

    }
}