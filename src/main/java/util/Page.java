package util;

import java.util.ArrayList;
import java.util.List;

public final class Page<T> {
    private final List<T> items;
    private final int pageNumber;
    private final int totalPages;
    private final int totalItems;

    private Page(List<T> items, int pageNumber, int totalPages, int totalItems) {
        this.items = items;
        this.pageNumber = pageNumber;
        this.totalPages = totalPages;
        this.totalItems = totalItems;
    }

    public static <T> Page<T> of(List<T> items, String requestedPage, int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("Page size must be positive");
        }
        int page = 1;
        if (requestedPage != null && !requestedPage.isBlank()) {
            try {
                page = Integer.parseInt(requestedPage);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Page must be a positive number");
            }
            if (page < 1) {
                throw new IllegalArgumentException("Page must be a positive number");
            }
        }
        int totalItems = items.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));
        page = Math.min(page, totalPages);
        int from = (page - 1) * pageSize;
        int to = Math.min(from + pageSize, totalItems);
        return new Page<>(new ArrayList<>(items.subList(from, to)), page, totalPages, totalItems);
    }

    public List<T> getItems() {
        return items;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public int getTotalItems() {
        return totalItems;
    }
}
