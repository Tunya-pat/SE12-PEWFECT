package com.example.project.shop.model;

import java.time.LocalTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.convert.ValueConverter;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "shops")
public record Shop(
        @Id Integer id,
        String name,
        String location,
        String category,
        int maxQueue,
        @ValueConverter(ShopTimeConverter.class) LocalTime openTime,
        @ValueConverter(ShopTimeConverter.class) LocalTime endTime
) {}
