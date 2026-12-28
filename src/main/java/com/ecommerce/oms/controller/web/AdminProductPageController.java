package com.ecommerce.oms.controller.web;

import com.ecommerce.oms.dto.ProductRequest;
import com.ecommerce.oms.dto.ProductResponse;
import com.ecommerce.oms.exception.ApiException;
import com.ecommerce.oms.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductPageController {

    private final ProductService productService;

    public AdminProductPageController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("productPage", productService.searchProducts(
                null, null, null, null, false, false, page, 20, "newest"));
        return "admin/products";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("productRequest", new ProductRequest());
        model.addAttribute("isEdit", false);
        return "admin/product-form";
    }

    @PostMapping
    public String createSubmit(
            @Valid @ModelAttribute("productRequest") ProductRequest request,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("isEdit", false);
            return "admin/product-form";
        }
        try {
            productService.createProduct(request);
            return "redirect:/admin/products?created=true";
        } catch (ApiException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("isEdit", false);
            return "admin/product-form";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        ProductResponse existing = productService.getAnyProduct(id);
        ProductRequest form = new ProductRequest();
        form.setSku(existing.sku());
        form.setName(existing.name());
        form.setDescription(existing.description());
        form.setCategory(existing.category());
        form.setPrice(existing.price());
        form.setStockQuantity(existing.stockQuantity());
        form.setActive(existing.active());

        model.addAttribute("productId", id);
        model.addAttribute("productRequest", form);
        model.addAttribute("isEdit", true);
        return "admin/product-form";
    }

    @PostMapping("/{id}")
    public String updateSubmit(
            @PathVariable Long id,
            @Valid @ModelAttribute("productRequest") ProductRequest request,
            BindingResult bindingResult,
            Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("productId", id);
            model.addAttribute("isEdit", true);
            return "admin/product-form";
        }
        try {
            productService.updateProduct(id, request);
            return "redirect:/admin/products?updated=true";
        } catch (ApiException ex) {
            model.addAttribute("productId", id);
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("isEdit", true);
            return "admin/product-form";
        }
    }

    @PostMapping("/{id}/delete")
    public String deactivate(@PathVariable Long id) {
        productService.deactivateProduct(id);
        return "redirect:/admin/products?deleted=true";
    }
}
