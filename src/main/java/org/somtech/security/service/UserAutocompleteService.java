package org.somtech.security.service;

import org.somtech.dto.UserAutocompleteDto;
import org.somtech.model.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface UserAutocompleteService {
    /**
     * Search for users matching the given query with pagination
     * @param query The search term to look for in username, real name, or email
     * @param pageable Pagination and sorting information
     * @return Page of matching user DTOs
     */
    Page<UserAutocompleteDto> search(String query, Pageable pageable);

    /**
     * Add or update a user in the autocomplete cache
     * @param user The user to add or update
     */
    void addOrUpdateUser(User user);

    /**
     * Remove a user from the autocomplete cache
     * @param userId The ID of the user to remove
     */
    void removeUser(Long userId);
}