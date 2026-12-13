package com.travelmate.service;

import com.travelmate.dto.MiscDtos.ConversionDto;
import com.travelmate.dto.MiscDtos.CurrencyDto;
import com.travelmate.dto.MiscDtos.RatesDto;
import com.travelmate.dto.MiscDtos.RateRowDto;
import com.travelmate.entity.ExchangeRate;
import com.travelmate.entity.enums.RateSource;
import com.travelmate.exception.BadRequestException;
import com.travelmate.repository.CurrencyRepository;
import com.travelmate.repository.ExchangeRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multi-currency support. Rates are stored relative to USD and are configured, not fetched live:
 * seeded rates are labelled DEMO and admins can replace them (MANUAL). Every conversion reports its
 * source and timestamp so demo rates are never presented as live market rates.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CurrencyService {
    public static final List<String> SUPPORTED = List.of("INR", "USD", "EUR", "GBP", "AED", "SGD", "THB", "NPR", "LKR", "JPY", "AUD");

    private final ExchangeRateRepository rateRepository;
    private final CurrencyRepository currencyRepository;

    private final Map<String, ExchangeRate> cache = new ConcurrentHashMap<>();

    public record RateQuote(BigDecimal rate, RateSource source, LocalDateTime timestamp) {
    }

    public List<CurrencyDto> currencies() {
        return currencyRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(c -> new CurrencyDto(c.getCode(), c.getName(), c.getSymbol(), c.getDecimals())).toList();
    }

    public void validateSupported(String code) {
        if (code == null || !SUPPORTED.contains(code.toUpperCase())) {
            throw new BadRequestException("UNSUPPORTED_CURRENCY", "Unsupported currency: " + code
                    + ". Supported: " + String.join(", ", SUPPORTED));
        }
    }

    private synchronized void ensureLoaded() {
        if (cache.isEmpty()) {
            rateRepository.findByBaseCurrency("USD").forEach(r -> cache.put(r.getTargetCurrency(), r));
        }
    }

    public static int severity(RateSource s) {
        return switch (s) {
            case IDENTITY -> 0;
            case MANUAL -> 1;
            case DEMO -> 2;
        };
    }

    public RateQuote quote(String from, String to) {
        from = from.toUpperCase();
        to = to.toUpperCase();
        validateSupported(from);
        validateSupported(to);
        if (from.equals(to)) {
            return new RateQuote(BigDecimal.ONE, RateSource.IDENTITY, LocalDateTime.now());
        }
        ensureLoaded();
        ExchangeRate rf = cache.get(from);
        ExchangeRate rt = cache.get(to);
        if (rf == null || rt == null) {
            throw new BadRequestException("RATE_UNAVAILABLE", "No exchange rate configured for " + from + "/" + to
                    + ". An admin can add it under Admin > Currency rates.");
        }
        BigDecimal rate = rt.getRate().divide(rf.getRate(), 8, RoundingMode.HALF_UP);
        RateSource sf = rf.getSource();
        RateSource st = rt.getSource();
        RateSource source = severity(sf) >= severity(st) ? sf : st;
        if (source == RateSource.IDENTITY) {
            source = RateSource.MANUAL;
        }
        LocalDateTime ts = rf.getFetchedAt().isBefore(rt.getFetchedAt()) ? rf.getFetchedAt() : rt.getFetchedAt();
        return new RateQuote(rate, source, ts);
    }

    public BigDecimal convert(BigDecimal amount, String from, String to) {
        return convert(amount, quote(from, to));
    }

    public static BigDecimal convert(BigDecimal amount, RateQuote quote) {
        return amount.multiply(quote.rate()).setScale(2, RoundingMode.HALF_UP);
    }

    public ConversionDto conversion(BigDecimal amount, String from, String to) {
        RateQuote q = quote(from, to);
        return new ConversionDto(from.toUpperCase(), to.toUpperCase(), amount, convert(amount, q), q.rate(),
                q.source(), q.timestamp(), notice(q.source(), q.timestamp()));
    }

    public RatesDto rates(String base) {
        String b = base == null ? "USD" : base.toUpperCase();
        validateSupported(b);
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        RateSource worst = RateSource.IDENTITY;
        LocalDateTime oldest = LocalDateTime.now();
        for (String c : SUPPORTED) {
            RateQuote q;
            try {
                q = quote(b, c);
            } catch (BadRequestException e) {
                continue;
            }
            rates.put(c, q.rate());
            if (severity(q.source()) > severity(worst)) {
                worst = q.source();
            }
            if (q.source() != RateSource.IDENTITY && q.timestamp().isBefore(oldest)) {
                oldest = q.timestamp();
            }
        }
        return new RatesDto(b, rates, worst, oldest, notice(worst, oldest));
    }

    public static String notice(RateSource source, LocalDateTime ts) {
        String when = ts == null ? "unknown date" : ts.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        return switch (source) {
            case DEMO -> "Approximate demo rate (" + when + "), not a live market rate. Ask an admin to update it.";
            case MANUAL -> "Rate set by an admin on " + when + ". Not a live market rate.";
            case IDENTITY -> "No conversion needed.";
        };
    }

    public List<RateRowDto> rateTable() {
        return rateRepository.findByBaseCurrency("USD").stream()
                .sorted(java.util.Comparator.comparing(ExchangeRate::getTargetCurrency))
                .map(r -> new RateRowDto(r.getTargetCurrency(), r.getRate(), r.getSource(), r.getFetchedAt())).toList();
    }

    /** Admin: set "1 USD = perUsd units of currency". */
    @Transactional
    public RateRowDto updateRate(String currency, BigDecimal perUsd) {
        String code = currency.toUpperCase();
        validateSupported(code);
        if ("USD".equals(code)) {
            throw new BadRequestException("BASE_CURRENCY", "USD is the base currency and is always 1.");
        }
        ExchangeRate r = rateRepository.findByBaseCurrencyAndTargetCurrency("USD", code).orElseGet(() -> {
            ExchangeRate n = new ExchangeRate();
            n.setBaseCurrency("USD");
            n.setTargetCurrency(code);
            return n;
        });
        r.setRate(perUsd.setScale(8, RoundingMode.HALF_UP));
        r.setSource(RateSource.MANUAL);
        r.setFetchedAt(LocalDateTime.now());
        rateRepository.save(r);
        cache.clear();
        log.info("Exchange rate USD->{} set to {}", code, perUsd);
        return new RateRowDto(code, r.getRate(), r.getSource(), r.getFetchedAt());
    }

    /** Test/admin hook to reload cached rates after manual changes. */
    public void clearCache() {
        cache.clear();
    }
}
