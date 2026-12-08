package com.example.project.shop.model;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.springframework.data.mongodb.core.convert.MongoConversionContext;
import org.springframework.data.mongodb.core.convert.MongoValueConverter;

public class ShopTimeConverter implements MongoValueConverter<LocalTime, String> {
    @Override
    public LocalTime read(String value, MongoConversionContext context) {
        return LocalTime.parse(value, DateTimeFormatter.ISO_LOCAL_TIME);
    }

    @Override
    public String write(LocalTime value, MongoConversionContext context) {
        return value.format(DateTimeFormatter.ISO_LOCAL_TIME);
    }
}
