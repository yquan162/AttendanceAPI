package org.somtech.impl;

import org.apache.commons.collections4.Trie;
import org.apache.commons.collections4.trie.PatriciaTrie;
import org.somtech.dto.UserAutocompleteDto;
import org.somtech.model.entity.User;
import org.somtech.repository.UserRepository;
import org.somtech.security.service.UserAutocompleteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class UserAutocompleteServiceImpl implements UserAutocompleteService {

    private final UserRepository userRepository;
    private final Trie<String, List<UserAutocompleteDto>> usernameTrie = new PatriciaTrie<>();
    private final Trie<String, List<UserAutocompleteDto>> realNameTrie = new PatriciaTrie<>();
    private final Trie<String, List<UserAutocompleteDto>> emailTrie = new PatriciaTrie<>();
    private final Map<Long, UserAutocompleteDto> userDtoCache = new ConcurrentHashMap<>();

    @Autowired
    public UserAutocompleteServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
        // Initial loading of the tries
        refreshCache();
    }

    @Override
    public Page<UserAutocompleteDto> search(String query, Pageable pageable) {
        if (query == null || query.trim().isEmpty()) {
            return Page.empty(pageable);
        }

        String normalizedQuery = query.toLowerCase();

        Set<UserAutocompleteDto> results = new HashSet<>();

        usernameTrie.prefixMap(normalizedQuery).values().stream()
                .flatMap(Collection::stream)
                .forEach(results::add);

        realNameTrie.prefixMap(normalizedQuery).values().stream()
                .flatMap(Collection::stream)
                .forEach(results::add);

        emailTrie.prefixMap(normalizedQuery).values().stream()
                .flatMap(Collection::stream)
                .forEach(results::add);

        for (Map.Entry<String, List<UserAutocompleteDto>> entry : usernameTrie.entrySet()) {
            if (entry.getKey().contains(normalizedQuery)) {
                results.addAll(entry.getValue());
            }
        }

        for (Map.Entry<String, List<UserAutocompleteDto>> entry : realNameTrie.entrySet()) {
            if (entry.getKey().contains(normalizedQuery)) {
                results.addAll(entry.getValue());
            }
        }

        for (Map.Entry<String, List<UserAutocompleteDto>> entry : emailTrie.entrySet()) {
            if (entry.getKey().contains(normalizedQuery)) {
                results.addAll(entry.getValue());
            }
        }

        // Convert to list for sorting and pagination
        List<UserAutocompleteDto> resultList = new ArrayList<>(results);
        sortResults(resultList, pageable.getSort());

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), resultList.size());

        if (start >= resultList.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, resultList.size());
        }

        List<UserAutocompleteDto> pageContent = resultList.subList(start, end);

        return new PageImpl<>(pageContent, pageable, resultList.size());
    }

    private void sortResults(List<UserAutocompleteDto> results, Sort sort) {
        if (sort.isUnsorted()) {
            // Default sort by username if no sort is specified
            results.sort(Comparator.comparing(UserAutocompleteDto::getUsername));
            return;
        }

        Comparator<UserAutocompleteDto> comparator = null;

        for (Sort.Order order : sort) {
            Comparator<UserAutocompleteDto> propertyComparator = getComparatorForProperty(order.getProperty());

            if (order.isDescending()) {
                propertyComparator = propertyComparator.reversed();
            }

            if (comparator == null) {
                comparator = propertyComparator;
            } else {
                comparator = comparator.thenComparing(propertyComparator);
            }
        }

        results.sort(comparator != null ? comparator : Comparator.comparing(UserAutocompleteDto::getUsername));
    }

    private Comparator<UserAutocompleteDto> getComparatorForProperty(String property) {
        return switch(property.toLowerCase()) {
            case "username" -> Comparator.comparing(UserAutocompleteDto::getUsername,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "realname" -> Comparator.comparing(UserAutocompleteDto::getRealName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "email" -> Comparator.comparing(UserAutocompleteDto::getEmail,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "role" -> Comparator.comparing(UserAutocompleteDto::getRole,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "id" -> Comparator.comparing(UserAutocompleteDto::getId);
            default -> Comparator.comparing(UserAutocompleteDto::getUsername,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
        };
    }

    @Override
    public void addOrUpdateUser(User user) {
        UserAutocompleteDto dto = new UserAutocompleteDto(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getEmail(),
                user.getRole()
        );

        userDtoCache.put(user.getId(), dto);

        removeUserFromTries(user.getId());

        addUserToTries(dto);
    }

    @Override
    public void removeUser(Long userId) {
        removeUserFromTries(userId);
        userDtoCache.remove(userId);
    }

    private void removeUserFromTries(Long userId) {
        UserAutocompleteDto existingDto = userDtoCache.get(userId);
        if (existingDto != null) {
            String usernameKey = existingDto.getUsername().toLowerCase();
            List<UserAutocompleteDto> usernameEntries = usernameTrie.get(usernameKey);
            if (usernameEntries != null) {
                usernameEntries.removeIf(dto -> dto.getId().equals(userId));
                if (usernameEntries.isEmpty()) {
                    usernameTrie.remove(usernameKey);
                }
            }

            if (existingDto.getRealName() != null) {
                String realNameKey = existingDto.getRealName().toLowerCase();
                List<UserAutocompleteDto> realNameEntries = realNameTrie.get(realNameKey);
                if (realNameEntries != null) {
                    realNameEntries.removeIf(dto -> dto.getId().equals(userId));
                    if (realNameEntries.isEmpty()) {
                        realNameTrie.remove(realNameKey);
                    }
                }
            }

            if (existingDto.getEmail() != null) {
                String emailKey = existingDto.getEmail().toLowerCase();
                List<UserAutocompleteDto> emailEntries = emailTrie.get(emailKey);
                if (emailEntries != null) {
                    emailEntries.removeIf(dto -> dto.getId().equals(userId));
                    if (emailEntries.isEmpty()) {
                        emailTrie.remove(emailKey);
                    }
                }
            }
        }
    }

    private void addUserToTries(UserAutocompleteDto dto) {
        String usernameKey = dto.getUsername().toLowerCase();
        usernameTrie.computeIfAbsent(usernameKey, k -> new ArrayList<>()).add(dto);

        if (dto.getRealName() != null && !dto.getRealName().isEmpty()) {
            String realNameKey = dto.getRealName().toLowerCase();
            realNameTrie.computeIfAbsent(realNameKey, k -> new ArrayList<>()).add(dto);
        }

        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            String emailKey = dto.getEmail().toLowerCase();
            emailTrie.computeIfAbsent(emailKey, k -> new ArrayList<>()).add(dto);
        }
    }

    @Scheduled(fixedRateString = "${user.autocomplete.refresh.rate:3600000}")
    public void refreshCache() {
        usernameTrie.clear();
        realNameTrie.clear();
        emailTrie.clear();
        userDtoCache.clear();

        List<User> allUsers = userRepository.findAll();
        for (User user : allUsers) {
            UserAutocompleteDto dto = new UserAutocompleteDto(
                    user.getId(),
                    user.getUsername(),
                    user.getRealName(),
                    user.getEmail(),
                    user.getRole()
            );
            userDtoCache.put(user.getId(), dto);
            addUserToTries(dto);
        }
    }
}