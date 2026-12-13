package com.travelmate.mapper;

import com.travelmate.dto.ActivityDtos.ActivityDto;
import com.travelmate.dto.BookingDtos.BookingRecordDto;
import com.travelmate.dto.DestinationDtos.AttractionDto;
import com.travelmate.dto.DestinationDtos.DestinationDto;
import com.travelmate.dto.DestinationDtos.StateDto;
import com.travelmate.dto.ExpenseDtos.ExpenseDto;
import com.travelmate.dto.ItineraryDtos.ItineraryItemDto;
import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.entity.enums.MemberRole;
import com.travelmate.dto.ExpenseDtos.SettlementDto;
import com.travelmate.dto.ExpenseDtos.SplitDto;
import com.travelmate.dto.GroupDtos.CommentDto;
import com.travelmate.dto.GroupDtos.InvitationDto;
import com.travelmate.dto.GroupDtos.MemberDto;
import com.travelmate.dto.HotelDtos.HotelDto;
import com.travelmate.dto.HotelDtos.PriceBand;
import com.travelmate.dto.HotelDtos.SearchLinks;
import com.travelmate.dto.MiscDtos.NotificationDto;
import com.travelmate.dto.TransportDtos.ProviderDto;
import com.travelmate.dto.UserDtos.PreferenceDto;
import com.travelmate.dto.UserDtos.UserDto;
import com.travelmate.dto.UserDtos.UserSummary;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.PriceTier;
import com.travelmate.util.MapLinks;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Central entity to DTO mapping. Entities are never exposed through the API. */
public final class DtoMapper {
    public static final String HOTEL_NOTICE = "TravelMate does not take hotel reservations or show live prices. "
            + "The price band is a typical range for this tier in India, not a quote. Check rates and availability "
            + "with the property or a booking site, then record your booking in TravelMate.";

    private DtoMapper() {
    }

    public static UserDto toUserDto(User u) {
        UserPreference p = u.getPreference();
        PreferenceDto pref = p == null ? new PreferenceDto(null, "INR", List.of(), null, true)
                : new PreferenceDto(p.getTravelStyle(), p.getPreferredCurrency(), p.getInterests(), p.getHomeCity(),
                p.isNotificationsEnabled());
        List<String> roles = u.getRoles().stream().map(r -> r.getName().name().replace("ROLE_", "")).sorted().toList();
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getBio(), u.getHomeState(),
                u.getAvatarUrl(), roles, u.isEnabled(), pref, u.getCreatedAt());
    }

    public static UserSummary toUserSummary(User u) {
        return new UserSummary(u.getId(), u.getFullName(), u.getEmail(), u.getAvatarUrl());
    }

    public static StateDto toStateDto(State s, long destinationCount) {
        return new StateDto(s.getId(), s.getCode(), s.getSlug(), s.getName(), s.getRegionType(), s.getCapital(),
                s.getZone(), s.getLatitude(), s.getLongitude(), s.getDescription(), s.getOfficialTourismWebsite(),
                s.getWikipediaTitle(), s.getHeroImageUrl(), destinationCount);
    }

    public static String placeLabel(Destination d) {
        String district = d.getDistrict() == null ? null : d.getDistrict().getName();
        String context = d.getNearestTown() != null && !d.getNearestTown().equalsIgnoreCase(d.getName())
                && d.getNearestTown().length() > 0 ? d.getNearestTown() : district;
        return MapLinks.label(d.getName(), context, d.getStateName());
    }

    public static DestinationDto toDestinationDto(Destination d) {
        State s = d.getState();
        return new DestinationDto(d.getId(), d.getName(), d.getSlug(), s == null ? null : s.getId(),
                s == null ? null : s.getName(), s == null ? null : s.getSlug(), s == null ? null : s.getRegionType(),
                d.getDistrict() == null ? null : d.getDistrict().getName(), d.getNearestTown(), d.getCountry(),
                d.getCategory(), d.getDescription(), d.getLatitude(), d.getLongitude(), d.isCoordinatesApproximate(),
                d.getMainImageUrl(), d.getWikipediaTitle(), d.getImageCredit(), d.getBestSeason(),
                d.getRecommendedDurationDays(), d.getEstimatedDailyBudget(), d.getCurrency(), d.isBudgetIsEstimate(),
                d.getBudgetTier(), d.getPopularity(), new ArrayList<>(d.getTags()), d.getRating(), d.getReviewCount(),
                d.isFeatured(), MapLinks.forPlace(placeLabel(d)));
    }

    public static AttractionDto toAttractionDto(Attraction a) {
        Destination d = a.getDestination();
        String label = MapLinks.label(a.getName(), d.getName(), d.getStateName());
        return new AttractionDto(a.getId(), d.getId(), a.getName(), a.getCategory(), a.getDescription(),
                a.getLatitude(), a.getLongitude(), a.getOpeningHours(), a.getEntryFee(), a.getOfficialWebsite(),
                a.getSourceName(), MapLinks.forPlace(label));
    }

    public static ActivityDto toActivityDto(Activity a, Double distanceKm) {
        Destination d = a.getDestination();
        String place = a.getAttraction() != null ? a.getAttraction().getName() : d.getName();
        String label = MapLinks.label(place, d.getName(), d.getStateName());
        return new ActivityDto(a.getId(), d.getId(), d.getName(), d.getStateName(),
                a.getAttraction() == null ? null : a.getAttraction().getId(), a.getName(), a.getDescription(),
                a.getCategory(), a.resolvedLatitude(), a.resolvedLongitude(), a.getDurationHours(),
                a.getEstimatedCost(), a.getCurrency(), a.isCostIsEstimate(), a.getBestTime(),
                new ArrayList<>(a.getTags()), a.getRating(), a.getReviewCount(), distanceKm,
                a.getAttraction() != null ? a.getAttraction().getName() : d.getWikipediaTitle(),
                MapLinks.forPlace(label));
    }

    /** Typical nightly ranges per tier in India (INR). Indicative only and labelled as such in the UI. */
    public static PriceBand priceBand(Hotel h) {
        if (h.getEstPriceMin() != null || h.getEstPriceMax() != null) {
            return new PriceBand(h.getEstPriceMin(), h.getEstPriceMax(), h.getCurrency(),
                    "Indicative range provided for this listing - not a quote");
        }
        PriceTier t = h.getPriceTier();
        BigDecimal min = switch (t) {
            case BUDGET -> BigDecimal.valueOf(800);
            case MID_RANGE -> BigDecimal.valueOf(2500);
            case PREMIUM -> BigDecimal.valueOf(6000);
            case LUXURY -> BigDecimal.valueOf(15000);
        };
        BigDecimal max = switch (t) {
            case BUDGET -> BigDecimal.valueOf(2500);
            case MID_RANGE -> BigDecimal.valueOf(6000);
            case PREMIUM -> BigDecimal.valueOf(15000);
            case LUXURY -> null;
        };
        return new PriceBand(min, max, "INR", "Typical nightly range for this tier in India - not a quote");
    }

    public static HotelDto toHotelDto(Hotel h) {
        Destination d = h.getDestination();
        String label = MapLinks.label(h.getName(), h.getArea(), d.getName(), d.getStateName());
        SearchLinks links = new SearchLinks(
                "https://www.google.com/travel/search?q=" + java.net.URLEncoder.encode(h.getName() + " " + d.getName(),
                        java.nio.charset.StandardCharsets.UTF_8),
                MapLinks.search(label), h.getWebsite());
        return new HotelDto(h.getId(), d.getId(), d.getName(), d.getStateName(), h.getName(), h.getPropertyType(),
                h.getPriceTier(), priceBand(h), h.getArea(), h.getAddress(), h.getDescription(), h.getLatitude(),
                h.getLongitude(), new ArrayList<>(h.getAmenities()), h.getWebsite(), h.isUserContributed(),
                h.getRating(), h.getReviewCount(), links, HOTEL_NOTICE);
    }

    public static ProviderDto toProviderDto(TransportOption t) {
        return new ProviderDto(t.getId(), t.getName(), t.getTransportType(), t.getCoverage(), t.getWebsite(),
                t.getNotes());
    }

    public static BookingRecordDto toBookingRecordDto(BookingRecord b, Long expenseId) {
        return new BookingRecordDto(b.getId(), b.getTrip() == null ? null : b.getTrip().getId(),
                b.getTrip() == null ? null : b.getTrip().getName(), b.getHotel() == null ? null : b.getHotel().getId(),
                b.getHotel() == null ? null : b.getHotel().getName(), b.getBookingType(), b.getStatus(), b.getTitle(),
                b.getProviderName(), b.getProviderUrl(), b.getReferenceNumber(), b.getFromLocation(),
                b.getToLocation(), b.getStartAt(), b.getEndAt(), b.getTravellerCount(), b.getAmount(), b.getCurrency(),
                b.getNotes(), b.getItineraryItem() == null ? null : b.getItineraryItem().getId(), expenseId,
                b.getUser().getId(), b.getUser().getFullName(), b.getCreatedAt(), b.getUpdatedAt());
    }

    public static TripDto toTripDto(Trip t, MemberRole myRole, long memberCount, BigDecimal totalSpent) {
        Destination d = t.getDestination();
        String cover = t.getCoverImage();
        if ((cover == null || cover.isBlank()) && d != null) {
            cover = d.getMainImageUrl();
        }
        return new TripDto(t.getId(), t.getName(), d == null ? null : d.getId(), t.getDestinationName(),
                d == null ? null : d.getSlug(), d == null ? null : d.getStateName(),
                d == null ? null : d.getWikipediaTitle(), d == null ? null : d.getLatitude(),
                d == null ? null : d.getLongitude(), cover, t.getStartDate(), t.getEndDate(), t.getDurationDays(),
                t.getTravellerCount(), t.getTotalBudget(), t.getCurrency(), t.getTravelStyle(), t.getInterests(),
                t.getNotes(), t.getVisibility(), t.getStatus(), t.isArchived(), t.getOwner().getId(),
                t.getOwner().getFullName(), myRole, memberCount, totalSpent, t.getCreatedAt());
    }

    public static ItineraryItemDto toItineraryItemDto(ItineraryItem i, List<Long> conflicts) {
        Activity a = i.getActivity();
        String directions = null;
        if (i.getLocationName() != null && !i.getLocationName().isBlank()) {
            directions = MapLinks.directions(MapLinks.label(i.getLocationName(), i.getTrip().getDestinationName()));
        } else if (i.getLatitude() != null && i.getLongitude() != null) {
            directions = MapLinks.directions(i.getLatitude().toPlainString() + "," + i.getLongitude().toPlainString());
        }
        return new ItineraryItemDto(i.getId(), i.getTrip().getId(), i.getTrip().getName(), i.getDayNumber(),
                i.getItemDate(), i.getSortOrder(), i.getTitle(), i.getDescription(), a == null ? null : a.getId(),
                a == null ? null : a.getName(), directions, i.getLocationName(),
                i.getLatitude(), i.getLongitude(), i.getStartTime(), i.getEndTime(), i.getEstimatedCost(),
                i.getCurrency(), i.getNotes(), i.isCompleted(), conflicts == null ? List.of() : conflicts);
    }

    public static ExpenseDto toExpenseDto(Expense e) {
        List<SplitDto> splits = e.getSplits().stream()
                .map(s -> new SplitDto(s.getUser().getId(), s.getUser().getFullName(), s.getShareAmount())).toList();
        return new ExpenseDto(e.getId(), e.getTrip().getId(), e.getTrip().getName(), e.getTitle(), e.getCategory(),
                e.getAmount(), e.getCurrency(), e.getAmountInTripCurrency(), e.getTrip().getCurrency(),
                e.getExchangeRate(), e.getRateSource(), e.getRateTimestamp(), e.getExpenseDate(), e.getNotes(),
                e.getSplitType(), e.getPaidBy().getId(), e.getPaidBy().getFullName(),
                e.getBookingRecord() == null ? null : e.getBookingRecord().getId(), splits, e.getCreatedAt());
    }

    public static SettlementDto toSettlementDto(ExpenseSettlement s) {
        return new SettlementDto(s.getId(), s.getFromUser().getId(), s.getFromUser().getFullName(),
                s.getToUser().getId(), s.getToUser().getFullName(), s.getAmount(), s.getCurrency(), s.getNotes(),
                s.getSettledAt());
    }

    public static MemberDto toMemberDto(TripMember m) {
        User u = m.getUser();
        return new MemberDto(m.getId(), u.getId(), u.getFullName(), u.getEmail(), u.getAvatarUrl(), m.getRole(),
                m.getJoinedAt());
    }

    public static InvitationDto toInvitationDto(TripInvitation i) {
        Trip t = i.getTrip();
        return new InvitationDto(i.getId(), t.getId(), t.getName(), t.getDestinationName(), t.getStartDate(),
                t.getEndDate(), i.getInvitedEmail(), i.getInvitedBy().getFullName(), i.getRole(), i.getStatus(),
                i.getMessage(), i.getCreatedAt());
    }

    public static CommentDto toCommentDto(TripComment c) {
        return new CommentDto(c.getId(), c.getUser().getId(), c.getUser().getFullName(), c.getUser().getAvatarUrl(),
                c.getContent(), c.getActivity() == null ? null : c.getActivity().getId(),
                c.getActivity() == null ? null : c.getActivity().getName(), c.isSuggestion(), c.getCreatedAt());
    }

    public static NotificationDto toNotificationDto(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getLink(),
                n.getReferenceType(), n.getReferenceId(), n.isRead(), n.getCreatedAt());
    }
}
