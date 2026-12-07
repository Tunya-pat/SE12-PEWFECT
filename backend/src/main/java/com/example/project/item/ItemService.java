package com.example.project.item;

import com.example.project.item.dto.CreateItemRequest;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ItemService {
    private final ItemRepository repository;

    public ItemService(ItemRepository repository) {
        this.repository = repository;
    }

    public List<Item> list() {
        return repository.findAll();
    }

    public Item create(CreateItemRequest request) {
        Item item = new Item(request.name().trim(), request.description().trim());
        return repository.save(item);
    }
}
