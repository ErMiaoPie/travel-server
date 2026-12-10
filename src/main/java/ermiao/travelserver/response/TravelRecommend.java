package ermiao.travelserver.response;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class TravelRecommend {
    private String city;
    private Integer days;
    private BigDecimal totalBudget;
    private List<DailyItinerary> dailyItinerary;
    private BudgetBreakdown budgetBreakdown;
    private List<String> tips;
    private List<String> warnings;

    @Data
    public static class DailyItinerary {
        private Integer day;
        private String date;
        private Timeslot morning;
        private Timeslot afternoon;
        private Timeslot evening;
    }

    @Data
    public static class Timeslot {
        private String spot;
        private String duration;
        private String transportation;
        private String description;
        private String ticket;
    }

    @Data
    public static class BudgetBreakdown {
        private BigDecimal accommodation;
        private BigDecimal food;
        private BigDecimal transportation;
        private BigDecimal tickets;
        private BigDecimal other;
    }
}
