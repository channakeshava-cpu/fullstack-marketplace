package com.example.ecommerce.service;

import com.example.ecommerce.dto.ProductRequest;
import com.example.ecommerce.dto.ProductResponse;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.exception.ProductNotFoundException;
import com.example.ecommerce.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService{

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository){
        this.productRepository = productRepository;
    }

    public List<ProductResponse> getAllProducts(){
        return productRepository.findAll()
                .stream()
                .map(ProductResponse::new)
                .toList();
    }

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
}