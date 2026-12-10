package com.example.project.shop;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * S9 — แคตตาล็อกของร้าน ให้หน้าจองของทีมจองคิวดึงไปแทนข้อมูลจำลอง DEMO
 * GET /api/shops/{shopId}/services?activeOnly=true  และ  GET /api/shops/{shopId}/room-types?activeOnly=true
 */
@RestController
@RequestMapping("/api/shops/{shopId}")
public class ShopCatalogController {
    private final ShopCatalogService service;

    public ShopCatalogController(ShopCatalogService service) { this.service = service; }

    @GetMapping("/services")
    public List<ServiceOffering> services(@PathVariable String shopId,
                                          @RequestParam(defaultValue = "false") boolean activeOnly) {
        return service.services(shopId, activeOnly);
    }

    @PostMapping("/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceOffering createService(@PathVariable String shopId, @Valid @RequestBody ServiceOffering body) {
        return service.createService(shopId, body);
    }

    @PutMapping("/services/{id}")
    public ServiceOffering updateService(@PathVariable String shopId, @PathVariable String id,
                                         @Valid @RequestBody ServiceOffering body) {
        return service.updateService(shopId, id, body);
    }

    @DeleteMapping("/services/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteService(@PathVariable String shopId, @PathVariable String id) {
        service.deleteService(shopId, id);
    }

    @GetMapping("/room-types")
    public List<RoomType> roomTypes(@PathVariable String shopId,
                                    @RequestParam(defaultValue = "false") boolean activeOnly) {
        return service.roomTypes(shopId, activeOnly);
    }

    @PostMapping("/room-types")
    @ResponseStatus(HttpStatus.CREATED)
    public RoomType createRoomType(@PathVariable String shopId, @Valid @RequestBody RoomType body) {
        return service.createRoomType(shopId, body);
    }

    @PutMapping("/room-types/{id}")
    public RoomType updateRoomType(@PathVariable String shopId, @PathVariable String id,
                                   @Valid @RequestBody RoomType body) {
        return service.updateRoomType(shopId, id, body);
    }

    @DeleteMapping("/room-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRoomType(@PathVariable String shopId, @PathVariable String id) {
        service.deleteRoomType(shopId, id);
    }
}
