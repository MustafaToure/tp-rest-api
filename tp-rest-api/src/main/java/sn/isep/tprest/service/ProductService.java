package sn.isep.tprest.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.ProductRequest;
import sn.isep.tprest.dto.ProductResponse;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.exception.NotFoundException;
import sn.isep.tprest.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll() {
        return products.findAll().stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return ProductResponse.from(load(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest r) {
        FieldErrors e = new FieldErrors();
        String name = Validation.name(r.name(), e);
        String description = Validation.description(r.description(), e);
        BigDecimal price = Validation.price(r.price(), e);
        e.throwIfAny();
        return ProductResponse.from(products.save(new Product(name, description, price)));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest r) {
        Product p = load(id);   // un PUT ne cree jamais de ressource
        FieldErrors e = new FieldErrors();
        String name = Validation.name(r.name(), e);
        String description = Validation.description(r.description(), e);
        BigDecimal price = Validation.price(r.price(), e);
        e.throwIfAny();
        p.setName(name);
        p.setDescription(description);
        p.setPrice(price);
        return ProductResponse.from(products.saveAndFlush(p));
    }

    @Transactional
    public void delete(Long id) {
        if (!products.existsById(id)) throw new NotFoundException("Produit introuvable");
        products.deleteById(id);
    }

    private Product load(Long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("Produit introuvable"));
    }
}
