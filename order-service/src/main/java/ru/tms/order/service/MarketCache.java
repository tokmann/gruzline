package ru.tms.order.service;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Сброс кэша биржи заявок (Cache-Aside). Сброс выполняется после фиксации транзакции,
 * чтобы параллельный запрос не успел снова закэшировать устаревшие данные.
 */
@Component
public class MarketCache {
    public static final String NAME = "market";
    private final CacheManager cacheManager;

    public MarketCache(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evictNow();
                }
            });
        } else {
            evictNow();
        }
    }

    private void evictNow() {
        Cache cache = cacheManager.getCache(NAME);
        if (cache != null) {
            cache.clear();
        }
    }
}
