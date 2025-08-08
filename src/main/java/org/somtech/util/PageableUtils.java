package org.somtech.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.*;

/**
 * Utility class for creating and manipulating Pageable objects
 */
public class PageableUtils {

    // Default pagination values
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;  // Safety limit

    private PageableUtils() {
        // Prevent instantiation
    }

    /**
     * Create a Pageable object from request parameters with default sort
     *
     * @param page Page number (0-based)
     * @param size Page size
     * @param defaultSortProperty Default property to sort by if no sort specified
     * @param defaultSortDirection Default direction for the sort
     * @return Pageable object with the specified parameters
     */
    public static Pageable createPageable(Integer page, Integer size, String defaultSortProperty, Sort.Direction defaultSortDirection) {
        return createPageable(page, size, null, defaultSortProperty, defaultSortDirection);
    }

    /**
     * Create a Pageable object from request parameters
     *
     * @param page Page number (0-based)
     * @param size Page size
     * @param sortParams Array of sort parameters (e.g., "property,direction")
     * @param defaultSortProperty Default property to sort by if no sort specified
     * @param defaultSortDirection Default direction for the sort
     * @return Pageable object with the specified parameters
     */
    public static Pageable createPageable(
            Integer page,
            Integer size,
            String[] sortParams,
            String defaultSortProperty,
            Sort.Direction defaultSortDirection) {

        int pageNum = (page != null && page >= 0) ? page : DEFAULT_PAGE;
        int pageSize = (size != null && size > 0) ? Math.min(size, MAX_SIZE) : DEFAULT_SIZE;

        Sort sort = createSort(sortParams, defaultSortProperty, defaultSortDirection);

        return PageRequest.of(pageNum, pageSize, sort);
    }

    /**
     * Create a Sort object from sort parameters
     *
     * @param sortParams Array of sort parameters (e.g., "property,direction")
     * @param defaultProperty Default property to sort by if no sort specified
     * @param defaultDirection Default direction for the sort
     * @return Sort object with the specified parameters
     */
    public static Sort createSort(String[] sortParams, String defaultProperty, Sort.Direction defaultDirection) {
        if (sortParams == null || sortParams.length == 0) {
            return Sort.by(defaultDirection, defaultProperty);
        }

        List<Sort.Order> orders = new ArrayList<>();

        for (String sortParam : sortParams) {
            if (sortParam == null || sortParam.trim().isEmpty()) {
                continue;
            }

            String[] parts = sortParam.split(",");
            String property = parts[0].trim();

            if (property.isEmpty()) {
                continue;
            }

            if (parts.length > 1 && parts[1].equalsIgnoreCase("desc")) {
                orders.add(Sort.Order.desc(property));
            } else {
                orders.add(Sort.Order.asc(property));
            }
        }

        if (orders.isEmpty()) {
            return Sort.by(defaultDirection, defaultProperty);
        }

        return Sort.by(orders);
    }

    /**
     * Create a map of valid sort properties
     *
     * @param properties Array of valid sort properties
     * @return Map from property name to normalized property name
     */
    public static Map<String, String> createSortPropertyMap(String... properties) {
        Map<String, String> map = new HashMap<>();
        for (String property : properties) {
            map.put(property.toLowerCase(), property);
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Validate and normalize sort parameters
     *
     * @param sortParams Array of sort parameters (e.g., "property,direction")
     * @param validProperties Map of valid property names to their normalized forms
     * @param defaultProperty Default property to use if none or invalid specified
     * @return Validated and normalized sort parameters
     */
    public static String[] validateSortParams(String[] sortParams, Map<String, String> validProperties, String defaultProperty) {
        if (sortParams == null || sortParams.length == 0) {
            return new String[] { defaultProperty + ",asc" };
        }

        List<String> validatedParams = new ArrayList<>();

        for (String sortParam : sortParams) {
            if (sortParam == null || sortParam.trim().isEmpty()) {
                continue;
            }

            String[] parts = sortParam.split(",");
            String property = parts[0].trim().toLowerCase();

            if (validProperties.containsKey(property)) {
                String normalizedProperty = validProperties.get(property);
                String direction = parts.length > 1 && parts[1].equalsIgnoreCase("desc") ? "desc" : "asc";
                validatedParams.add(normalizedProperty + "," + direction);
            }
        }

        if (validatedParams.isEmpty()) {
            validatedParams.add(defaultProperty + ",asc");
        }

        return validatedParams.toArray(new String[0]);
    }

    /**
     * Creates a Pageable with only known and permitted properties for sorting
     *
     * @param page Page number (0-based)
     * @param size Page size
     * @param sortParams Array of sort parameters (e.g., "property,direction")
     * @param validProperties Map of valid property names to their normalized forms
     * @param defaultProperty Default property to sort by if no valid sort specified
     * @return Pageable with validated sorting
     */
    public static Pageable createSecurePageable(
            Integer page,
            Integer size,
            String[] sortParams,
            Map<String, String> validProperties,
            String defaultProperty) {

        String[] validatedSortParams = validateSortParams(sortParams, validProperties, defaultProperty);
        return createPageable(page, size, validatedSortParams, defaultProperty, Sort.Direction.ASC);
    }
}