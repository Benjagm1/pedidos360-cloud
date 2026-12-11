package com.pedidos360.catalog.service;

import com.pedidos360.catalog.dto.ProductCreateRequest;
import com.pedidos360.catalog.dto.ProductResponse;
import com.pedidos360.catalog.dto.ProductUpdateRequest;
import com.pedidos360.catalog.exception.InsufficientStockException;
import com.pedidos360.catalog.exception.ResourceNotFoundException;
import com.pedidos360.catalog.model.Product;
import com.pedidos360.catalog.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts(boolean onlyActive) {
        List<Product> products = onlyActive
                ? productRepository.findByActiveTrueOrderByIdAsc()
                : productRepository.findAllByOrderByIdAsc();
        return products.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id=" + id));
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse createProduct(ProductCreateRequest request) {
        Product product = new Product(
                request.name().trim(),
                request.description() != null ? request.description().trim() : null,
                request.price(),
                request.stock(),
                request.active() != null ? request.active() : Boolean.TRUE
        );
        Product saved = productRepository.save(product);
        log.info("Producto creado id={} name='{}' price={} stock={}", saved.getId(), saved.getName(), saved.getPrice(), saved.getStock());
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse updateProduct(Long id, ProductUpdateRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id=" + id));

        if (request.name() != null && !request.name().isBlank()) {
            product.setName(request.name().trim());
        }
        if (request.description() != null) {
            product.setDescription(request.description().trim());
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.stock() != null) {
            product.setStock(request.stock());
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }

        Product updated = productRepository.save(product);
        log.info("Producto actualizado id={} price={} stock={} active={}", updated.getId(), updated.getPrice(), updated.getStock(), updated.getActive());
        return ProductResponse.from(updated);
    }

    @Transactional
    public ProductResponse decrementStock(Long id, Integer quantity) {
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id=" + id));

        if (!Boolean.TRUE.equals(product.getActive())) {
            throw new InsufficientStockException("El producto id=" + id + " ('" + product.getName() + "') se encuentra inactivo.");
        }

        if (product.getStock() < quantity) {
            throw new InsufficientStockException(
                    "Stock insuficiente para producto id=" + id + " ('" + product.getName() + "'): disponible="
                            + product.getStock() + ", solicitado=" + quantity);
        }

        int newStock = product.getStock() - quantity;
        product.setStock(newStock);
        Product saved = productRepository.save(product);
        log.info("Stock descontado para producto id={} ('{}'): -{} unidades, stock restante={}",
                saved.getId(), saved.getName(), quantity, newStock);
        return ProductResponse.from(saved);
    }
}
