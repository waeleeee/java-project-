package service;

import entity.Intervention;
import entity.MaintenanceRequest;
import entity.TechnicianUnavailability;
import entity.User;
import enums.Priority;
import enums.RequestStatus;
import enums.RoleName;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import repository.InterventionRepository;
import repository.MaintenanceRequestRepository;
import repository.TechnicianUnavailabilityRepository;
import repository.UserRepository;
import util.AccessDeniedException;
import util.ConflictException;
import util.Db;
import util.Lang;
import util.NotFoundException;

public class PlanningService {
    public static final int DEFAULT_DURATION_MINUTES = PlanningRules.DEFAULT_DURATION_MINUTES;
    private static final int CALENDAR_EVENT_LIMIT = 500;
    private final InterventionRepository interventions = new InterventionRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();
    private final TechnicianUnavailabilityRepository unavailability = new TechnicianUnavailabilityRepository();
    private final UserRepository users = new UserRepository();

    public CalendarView calendar(Long currentUserId, RoleName role, String view, LocalDate anchor,
                                 Long technicianId, Long equipmentId, Priority priority) {
        requireCalendarRole(role);
        boolean weekView = "week".equals(view);
        LocalDate periodStart = weekView
                ? anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                : anchor.withDayOfMonth(1);
        LocalDate periodEnd = weekView ? periodStart.plusDays(7) : periodStart.plusMonths(1);
        LocalDate gridStart = weekView ? periodStart
                : periodStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate gridEnd = weekView ? periodEnd
                : periodEnd.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        Long filteredTechnician = role == RoleName.TECHNICIAN ? currentUserId : technicianId;
        return Db.read(() -> {
            List<Intervention> events = interventions.findCalendarEvents(filteredTechnician, equipmentId, priority,
                    gridStart.atStartOfDay(), gridEnd.atStartOfDay(), CALENDAR_EVENT_LIMIT);
            Map<LocalDate, List<Intervention>> byDay = new HashMap<>();
            for (Intervention intervention : events) {
                LocalDate firstDate = intervention.getScheduledDate().toLocalDate();
                if (firstDate.isBefore(gridStart)) {
                    firstDate = gridStart;
                }
                for (LocalDate date = firstDate; date.isBefore(gridEnd)
                        && date.atStartOfDay().isBefore(intervention.getPlannedEndDate()); date = date.plusDays(1)) {
                    byDay.computeIfAbsent(date, ignored -> new ArrayList<>()).add(intervention);
                }
            }
            List<CalendarWeek> weeks = new ArrayList<>();
            List<CalendarDay> days = new ArrayList<>();
            for (LocalDate date = gridStart; date.isBefore(gridEnd); date = date.plusDays(1)) {
                days.add(new CalendarDay(date, !date.isBefore(periodStart) && date.isBefore(periodEnd),
                        byDay.getOrDefault(date, List.of())));
                if (days.size() == 7) {
                    weeks.add(new CalendarWeek(days));
                    days = new ArrayList<>();
                }
            }
            return new CalendarView(weekView ? "week" : "month", periodStart, periodEnd,
                    gridStart, gridEnd, weeks);
        });
    }

    public List<TechnicianWorkload> workload(LocalDate from, LocalDate until) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = until.plusDays(1).atStartOfDay();
        return Db.read(() -> {
            Map<Long, Long> minutes = interventions.scheduledMinutesByTechnician(start, end);
            Map<Long, List<Intervention>> jobs = interventions.findCalendarEvents(null, null, null, start, end, 500)
                    .stream().filter(i -> i.getStatus() != RequestStatus.COMPLETED)
                    .collect(java.util.stream.Collectors.groupingBy(i -> i.getTechnician().getId()));
            List<TechnicianWorkload> result = new ArrayList<>();
            for (User technician : users.findEnabledByRoles(RoleName.TECHNICIAN)) {
                result.add(new TechnicianWorkload(technician, minutes.getOrDefault(technician.getId(), 0L),
                        jobs.getOrDefault(technician.getId(), List.of())));
            }
            result.sort(Comparator.comparingLong(TechnicianWorkload::getScheduledMinutes).reversed()
                    .thenComparing(item -> item.getTechnician().getLastName(),
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
            return result;
        });
    }

    public List<TechnicianSuggestion> suggestions(Long requestId, LocalDateTime start, int durationMinutes) {
        PlanningRules.requireFutureStart(start, LocalDateTime.now());
        LocalDateTime end = PlanningRules.plannedEnd(start, durationMinutes);
        return Db.read(() -> {
            MaintenanceRequest request = requests.findById(requestId);
            if (request == null) {
                throw new NotFoundException("Request not found");
            }
            if (request.getStatus() != RequestStatus.APPROVED) {
                throw new IllegalArgumentException("Technician suggestions are available for approved requests");
            }
            LocalDate weekStart = start.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            Map<Long, Long> minutes = interventions.scheduledMinutesByTechnician(weekStart.atStartOfDay(),
                    weekStart.plusDays(7).atStartOfDay());
            String requiredSpecialty = request.getEquipment().getRequiredSpecialty();
            List<TechnicianSuggestion> result = new ArrayList<>();
            for (User technician : users.findEnabledByRoles(RoleName.TECHNICIAN)) {
                String unavailableReason = null;
                if (!technician.isAvailable()) {
                    unavailableReason = "Not marked available for assignments";
                } else {
                    List<TechnicianUnavailability> periods = unavailability.findOverlapping(
                            technician.getId(), start, end);
                    if (!periods.isEmpty()) {
                        unavailableReason = "Unavailable: " + periods.get(0).getReason();
                    } else {
                        List<Intervention> overlapping = interventions.findOverlappingBookings(
                                technician.getId(), start, end, null);
                        if (!overlapping.isEmpty()) {
                            unavailableReason = "Overlaps intervention #" + overlapping.get(0).getId();
                        }
                    }
                }
                boolean specialtyMatch = requiredSpecialty == null || requiredSpecialty.isBlank()
                        || (technician.getSpecialty() != null
                        && technician.getSpecialty().toLowerCase().contains(requiredSpecialty.toLowerCase()));
                result.add(new TechnicianSuggestion(technician, minutes.getOrDefault(technician.getId(), 0L),
                        specialtyMatch, unavailableReason == null, unavailableReason));
            }
            result.sort(Comparator.comparing(TechnicianSuggestion::isAvailable, Comparator.reverseOrder())
                    .thenComparing(TechnicianSuggestion::isSpecialtyMatch, Comparator.reverseOrder())
                    .thenComparingLong(TechnicianSuggestion::getScheduledMinutes)
                    .thenComparing(item -> item.getTechnician().getLastName(),
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
            return result;
        });
    }

    public List<MaintenanceRequest> approvedRequests() {
        return Db.read(() -> requests.findApprovedForPlanning(100));
    }

    public List<TechnicianUnavailability> upcomingUnavailability() {
        return Db.read(() -> unavailability.findUpcoming(LocalDateTime.now(), 100));
    }

    public void addUnavailability(Long technicianId, LocalDateTime start, LocalDateTime end,
                                  String reason, Long actorId) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw new IllegalArgumentException("Choose a valid unavailability start and end");
        }
        if (reason == null || reason.isBlank() || reason.trim().length() > 500) {
            throw new IllegalArgumentException("A reason is required (up to 500 characters)");
        }
        Db.tx(() -> {
            User technician = users.lockForScheduling(technicianId);
            if (technician == null || technician.getRole() != RoleName.TECHNICIAN || !technician.isEnabled()) {
                throw new IllegalArgumentException("Select an enabled technician");
            }
            List<Intervention> bookings = interventions.findOverlappingBookings(technicianId, start, end, null);
            if (!bookings.isEmpty()) {
                throw new ConflictException("Intervention #" + bookings.get(0).getId()
                        + " overlaps this unavailability period; reschedule that work first.");
            }
            List<TechnicianUnavailability> existing = unavailability.findOverlapping(technicianId, start, end);
            if (!existing.isEmpty()) {
                throw new ConflictException("This period overlaps an existing unavailability entry.");
            }
            User actor = users.findById(actorId);
            TechnicianUnavailability period = new TechnicianUnavailability();
            period.setTechnician(technician);
            period.setStartsAt(start);
            period.setEndsAt(end);
            period.setReason(reason.trim());
            period.setCreatedBy(actor);
            unavailability.save(period);
        });
    }

    private static void requireCalendarRole(RoleName role) {
        if (role != RoleName.ADMIN && role != RoleName.MANAGER && role != RoleName.TECHNICIAN) {
            throw new AccessDeniedException("You cannot access the planning calendar");
        }
    }

    public static final class CalendarView {
        private final String view;
        private final LocalDate periodStart;
        private final LocalDate periodEnd;
        private final LocalDate gridStart;
        private final LocalDate gridEnd;
        private final List<CalendarWeek> weeks;

        CalendarView(String view, LocalDate periodStart, LocalDate periodEnd, LocalDate gridStart,
                     LocalDate gridEnd, List<CalendarWeek> weeks) {
            this.view = view;
            this.periodStart = periodStart;
            this.periodEnd = periodEnd;
            this.gridStart = gridStart;
            this.gridEnd = gridEnd;
            this.weeks = weeks;
        }

        public String getView() { return view; }
        public LocalDate getPeriodStart() { return periodStart; }
        public LocalDate getPeriodEnd() { return periodEnd; }
        public LocalDate getGridStart() { return gridStart; }
        public LocalDate getGridEnd() { return gridEnd; }
        public List<CalendarWeek> getWeeks() { return weeks; }
        public String getPeriodLabel() {
            Lang lang = Lang.current();
            String day = lang == Lang.FRENCH ? "d MMM" : "MMM d";
            return view.equals("week")
                    ? lang.date(periodStart, day) + " - " + lang.date(periodEnd.minusDays(1), day)
                    : lang.date(periodStart, "MMMM yyyy");
        }
        public String getPreviousAnchor() {
            return (view.equals("week") ? periodStart.minusWeeks(1) : periodStart.minusMonths(1)).toString();
        }
        public String getNextAnchor() {
            return (view.equals("week") ? periodStart.plusWeeks(1) : periodStart.plusMonths(1)).toString();
        }
    }

    public static final class CalendarWeek {
        private final List<CalendarDay> days;
        CalendarWeek(List<CalendarDay> days) { this.days = List.copyOf(days); }
        public List<CalendarDay> getDays() { return days; }
    }

    public static final class CalendarDay {
        private final LocalDate date;
        private final boolean inPeriod;
        private final List<Intervention> interventions;
        CalendarDay(LocalDate date, boolean inPeriod, List<Intervention> interventions) {
            this.date = date;
            this.inPeriod = inPeriod;
            this.interventions = List.copyOf(interventions);
        }
        public LocalDate getDate() { return date; }
        public boolean isInPeriod() { return inPeriod; }
        public List<Intervention> getInterventions() { return interventions; }
        public String getDayName() { return Lang.current().date(date, "EEE").substring(0, 3).toUpperCase(Locale.ROOT); }
    }

    public static final class TechnicianWorkload {
        private final User technician;
        private final long scheduledMinutes;
        private final List<Intervention> jobs;
        TechnicianWorkload(User technician, long scheduledMinutes, List<Intervention> jobs) {
            this.technician = technician;
            this.jobs = jobs;
            this.scheduledMinutes = scheduledMinutes;
        }
        public User getTechnician() { return technician; }
        public long getScheduledMinutes() { return scheduledMinutes; }
        public long getScheduledHours() { return (scheduledMinutes + 59) / 60; }
        /** Open work planned in the week, earliest first. */
        public List<Intervention> getJobs() { return jobs; }
        /** Share of a 40-hour week that is already planned. */
        public long getLoadPercent() { return Math.round(scheduledMinutes * 100.0 / (40 * 60)); }
    }

    public static final class TechnicianSuggestion {
        private final User technician;
        private final long scheduledMinutes;
        private final boolean specialtyMatch;
        private final boolean available;
        private final String unavailableReason;
        TechnicianSuggestion(User technician, long scheduledMinutes, boolean specialtyMatch,
                             boolean available, String unavailableReason) {
            this.technician = technician;
            this.scheduledMinutes = scheduledMinutes;
            this.specialtyMatch = specialtyMatch;
            this.available = available;
            this.unavailableReason = unavailableReason;
        }
        public User getTechnician() { return technician; }
        public long getScheduledMinutes() { return scheduledMinutes; }
        public long getScheduledHours() { return (scheduledMinutes + 59) / 60; }
        public boolean isSpecialtyMatch() { return specialtyMatch; }
        public boolean isAvailable() { return available; }
        public String getUnavailableReason() { return unavailableReason; }
    }
}
