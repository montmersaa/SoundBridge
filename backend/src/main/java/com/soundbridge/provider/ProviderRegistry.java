package com.soundbridge.provider;

import com.soundbridge.common.dto.Provider;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Looks up the adapter for a provider; a provider without an adapter bean is simply not supported yet. */
@Component
public class ProviderRegistry {

    private final Map<Provider, StreamingProviderAdapter> byProvider = new EnumMap<>(Provider.class);

    public ProviderRegistry(List<StreamingProviderAdapter> adapters) {
        adapters.forEach(a -> byProvider.put(a.provider(), a));
    }

    public Optional<StreamingProviderAdapter> find(Provider provider) {
        return Optional.ofNullable(byProvider.get(provider));
    }

    public StreamingProviderAdapter get(Provider provider) {
        return find(provider).orElseThrow(() -> new IllegalStateException(provider + " is not supported yet"));
    }
}
