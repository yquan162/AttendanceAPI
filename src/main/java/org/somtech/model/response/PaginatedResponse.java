package org.somtech.model.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;

@Schema(
        description = "Standard paginated response format",
        example = """
    {
        "content": [
            {
                "id": 1,
                "username": "john.doe",
                "role": "ROLE_USER"
            }
        ],
        "currentPage": 0,
        "pageSize": 10,
        "totalItems": 100,
        "totalPages": 10,
        "sort": {
            "orders": ["username,asc"]
        },
        "metadata": {
            "systemStatus": "ACTIVE"
        }
    }"""
)
public class PaginatedResponse<T> {
    @Schema(description = "List of items in current page", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<T> content;

    @Schema(description = "Current page number (0-based)", example = "0", requiredMode = Schema.RequiredMode.REQUIRED)
    private int currentPage;

    @Schema(description = "Number of items per page", example = "10", requiredMode = Schema.RequiredMode.REQUIRED)
    private int pageSize;

    @Schema(description = "Total number of items across all pages", example = "100", requiredMode = Schema.RequiredMode.REQUIRED)
    private long totalItems;

    @Schema(description = "Total number of pages", example = "10", requiredMode = Schema.RequiredMode.REQUIRED)
    private int totalPages;

    @Schema(description = "Sorting information")
    private SortInfo sort;

    @Schema(
            description = "Additional response metadata",
            example = "{\"systemVersion\": \"1.2.3\"}"
    )
    private Map<String, Object> metadata;

    public PaginatedResponse(Page<?> page, List<T> content, Map<String, Object> metadata) {
        this.content = content;
        this.currentPage = page.getNumber();
        this.pageSize = page.getSize();
        this.totalItems = page.getTotalElements();
        this.totalPages = page.getTotalPages();
        this.metadata = metadata;

        if (!page.getSort().isEmpty()) {
            this.sort = new SortInfo(
                    page.getSort().stream()
                            .map(order -> order.getProperty() + "," + order.getDirection())
                            .toList()
            );
        }
    }

    public PaginatedResponse(List<T> content, int currentPage, int pageSize,
                             long totalItems, int totalPages, Map<String, Object> metadata) {
        this.content = content;
        this.currentPage = currentPage;
        this.pageSize = pageSize;
        this.totalItems = totalItems;
        this.totalPages = totalPages;
        this.metadata = metadata;
        this.sort = null;
    }

    // Getters
    public List<T> getContent() { return content; }
    public int getCurrentPage() { return currentPage; }
    public int getPageSize() { return pageSize; }
    public long getTotalItems() { return totalItems; }
    public int getTotalPages() { return totalPages; }
    public SortInfo getSort() { return sort; }

    @Schema(description = "Sorting details")
    public static class SortInfo {
        @Schema(description = "Sort orders in 'property,direction' format",
                example = "[\"username,asc\",\"createdAt,desc\"]")
        private final List<String> orders;

        public SortInfo(List<String> orders) {
            this.orders = orders;
        }

        public List<String> getOrders() { return orders; }
    }
    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
