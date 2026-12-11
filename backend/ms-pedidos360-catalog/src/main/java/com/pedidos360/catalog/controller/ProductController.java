package com.pedidos360.catalog.controller;

import com.pedidos360.catalog.dto.ApiResponseDTO;
import com.pedidos360.catalog.dto.ProductCreateRequest;
import com.pedidos360.catalog.dto.ProductResponse;
import com.pedidos360.catalog.dto.ProductUpdateRequest;
import com.pedidos360.catalog.dto.StockDecrementRequest;
import com.pedidos360.catalog.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/catalog/products")
@Tag(name = "Catálogo de Productos", description = "CRUD de productos y control transaccional de stock en pedidos_catalog")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Listar productos", description = "Obtiene el catálogo de productos disponibles (por defecto todos o filtrable por ?onlyActive=true)")
    public ResponseEntity<ApiResponseDTO<List<ProductResponse>>> listProducts(
            @RequestParam(defaultValue = "false") boolean onlyActive) {
        List<ProductResponse> products = productService.listProducts(onlyActive);
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Productos obtenidos exitosamente.",
                products,
                products.size()
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener producto por ID", description = "Retorna el detalle y stock actual de un producto")
    public ResponseEntity<ApiResponseDTO<ProductResponse>> getProductById(@PathVariable Long id) {
        ProductResponse product = productService.getById(id);
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Producto obtenido exitosamente.",
                product,
                1L
        ));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('Admin', 'Operator')")
    @Operation(summary = "Crear producto", description = "Registra un nuevo producto en el catálogo (requiere rol Admin u Operator)")
    public ResponseEntity<ApiResponseDTO<ProductResponse>> createProduct(
            @Valid @RequestBody ProductCreateRequest request) {
        ProductResponse created = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponseDTO.ok(
                        HttpStatus.CREATED.value(),
                        "Producto creado exitosamente.",
                        created,
                        1L
                ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('Admin', 'Operator')")
    @Operation(summary = "Actualizar producto", description = "Actualiza precio, stock o atributos de un producto (requiere rol Admin u Operator)")
    public ResponseEntity<ApiResponseDTO<ProductResponse>> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {
        ProductResponse updated = productService.updateProduct(id, request);
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Producto actualizado exitosamente.",
                updated,
                1L
        ));
    }

    @PutMapping("/{id}/decrement")
    @PreAuthorize("hasAnyRole('Admin', 'Operator')")
    @Operation(summary = "Descontar stock de producto", description = "Descuenta stock validando disponibilidad suficiente con bloqueo pesimista")
    public ResponseEntity<ApiResponseDTO<ProductResponse>> decrementStock(
            @PathVariable Long id,
            @Valid @RequestBody StockDecrementRequest request) {
        ProductResponse updated = productService.decrementStock(id, request.quantity());
        return ResponseEntity.ok(ApiResponseDTO.ok(
                HttpStatus.OK.value(),
                "Stock descontado exitosamente.",
                updated,
                1L
        ));
    }
}
