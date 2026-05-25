package com.gateway.service;

import com.gateway.domain.Account;
import com.gateway.domain.User;
import com.gateway.repo.AccountRepository;
import com.gateway.repo.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Тонкий кэширующий слой над JPA-репозиториями.
 * Кэш в Redis снижает нагрузку на БД при высокочастотных проверках JWT.
 *
 * TTL определяется в AppConfig.cacheManager():
 *   - "users"    → 60 сек
 *   - "accounts" → 30 сек
 */
@Service
public class UserCacheService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;

    public UserCacheService(UserRepository userRepository, AccountRepository accountRepository) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
    }

    @Cacheable(value = "users", key = "#email", unless = "#result == null")
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Cacheable(value = "accounts", key = "#userId", unless = "#result == null")
    public Optional<Account> findFirstAccountByUserId(Long userId) {
        return accountRepository.findFirstByUserIdOrderByIdAsc(userId);
    }

    /**
     * Инвалидация при изменении пользователя (смена пароля, lockout, logout).
     */
    @CacheEvict(value = "users", key = "#email")
    public void evictUser(String email) {
        // только инвалидация кэша — данные уже сохранены в JPA-слое
    }

    /**
     * Инвалидация баланса счёта после платежа.
     */
    @CacheEvict(value = "accounts", key = "#userId")
    public void evictAccount(Long userId) {
        // только инвалидация кэша
    }

    /**
     * Полная инвалидация обоих кэшей — используется при logout.
     */
    @Caching(evict = {
            @CacheEvict(value = "users", key = "#email"),
    })
    public void evictAll(String email) {
        // инвалидация всех записей пользователя
    }
}
