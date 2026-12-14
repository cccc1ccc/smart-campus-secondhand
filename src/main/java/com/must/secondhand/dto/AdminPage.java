package com.must.secondhand.dto;

import java.util.List;

/** A simple page envelope for admin tables. */
public record AdminPage<T>(List<T> items, long total, int page, int size) {
}
