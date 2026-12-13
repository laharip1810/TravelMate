package com.travelmate.unit;

import com.travelmate.entity.ExchangeRate;
import com.travelmate.entity.enums.RateSource;
import com.travelmate.exception.BadRequestException;
import com.travelmate.repository.CurrencyRepository;
import com.travelmate.repository.ExchangeRateRepository;
import com.travelmate.service.CurrencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrencyServiceTest {
    private ExchangeRateRepository rates;
    private CurrencyService service;

    private static ExchangeRate rate(String target, String value, RateSource source, LocalDateTime at) {
        ExchangeRate r = new ExchangeRate();
        r.setBaseCurrency("USD");
        r.setTargetCurrency(target);
        r.setRate(new BigDecimal(value));
        r.setSource(source);
        r.setFetchedAt(at);
        return r;
    }

    @BeforeEach
    void setUp() {
        rates = mock(ExchangeRateRepository.class);
        service = new CurrencyService(rates, mock(CurrencyRepository.class));
    }

    @Test
    void convertsThroughUsdBase() {
        LocalDateTime now = LocalDateTime.now();
        when(rates.findByBaseCurrency("USD")).thenReturn(List.of(
                rate("USD", "1", RateSource.MANUAL, now), rate("INR", "83.5", RateSource.MANUAL, now),
                rate("EUR", "0.92", RateSource.MANUAL, now)));
        assertThat(service.convert(new BigDecimal("100"), "USD", "INR")).isEqualByComparingTo("8350.00");
        assertThat(service.convert(new BigDecimal("8350"), "INR", "USD")).isEqualByComparingTo("100.00");
        CurrencyService.RateQuote q = service.quote("EUR", "INR");
        assertThat(q.rate()).isEqualByComparingTo("90.76086957");
        assertThat(q.source()).isEqualTo(RateSource.MANUAL);
    }

    @Test
    void sameCurrencyIsIdentity() {
        CurrencyService.RateQuote q = service.quote("INR", "INR");
        assertThat(q.rate()).isEqualByComparingTo("1");
        assertThat(q.source()).isEqualTo(RateSource.IDENTITY);
    }

    @Test
    void demoRatesAreLabelledAsDemoAndNotLive() {
        LocalDateTime old = LocalDateTime.of(2026, 12, 1, 0, 0);
        when(rates.findByBaseCurrency("USD")).thenReturn(List.of(
                rate("USD", "1", RateSource.IDENTITY, old), rate("INR", "88", RateSource.DEMO, old)));
        CurrencyService.RateQuote q = service.quote("USD", "INR");
        assertThat(q.source()).isEqualTo(RateSource.DEMO);
        assertThat(CurrencyService.notice(q.source(), q.timestamp())).contains("not a live market rate");
    }

    @Test
    void worstSourceWinsWhenMixingManualAndDemo() {
        LocalDateTime now = LocalDateTime.now();
        when(rates.findByBaseCurrency("USD")).thenReturn(List.of(
                rate("INR", "88", RateSource.MANUAL, now), rate("GBP", "0.75", RateSource.DEMO, now)));
        assertThat(service.quote("INR", "GBP").source()).isEqualTo(RateSource.DEMO);
    }

    @Test
    void identityBaseIsReportedAsManualWhenConverting() {
        LocalDateTime now = LocalDateTime.now();
        when(rates.findByBaseCurrency("USD")).thenReturn(List.of(
                rate("USD", "1", RateSource.IDENTITY, now), rate("INR", "88", RateSource.MANUAL, now)));
        assertThat(service.quote("USD", "INR").source()).isEqualTo(RateSource.MANUAL);
    }

    @Test
    void rejectsUnsupportedCurrencies() {
        assertThatThrownBy(() -> service.quote("XYZ", "INR")).isInstanceOf(BadRequestException.class);
    }
}
