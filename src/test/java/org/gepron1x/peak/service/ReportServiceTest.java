package org.gepron1x.peak.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.gepron1x.peak.domain.Ascent;
import org.gepron1x.peak.domain.Climber;
import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.AscentRepository;
import org.gepron1x.peak.repository.ClimberRepository;
import org.gepron1x.peak.repository.MountainRepository;
import org.gepron1x.peak.repository.ParticipationRepository;
import org.gepron1x.peak.repository.ParticipationRepository.MountainClimberCountRow;
import org.gepron1x.peak.service.dto.ClimberMountainCount;
import org.gepron1x.peak.service.dto.ClimberStats;
import org.gepron1x.peak.service.dto.MountainClimberCount;
import org.gepron1x.peak.service.dto.PeriodReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private AscentRepository ascents;

    @Mock
    private ClimberRepository climbers;

    @Mock
    private MountainRepository mountains;

    @Mock
    private ParticipationRepository participations;

    @InjectMocks
    private ReportService service;

    @Test
    void periodReportMapsAscentsAndDistinctClimbers() {
        Ascent ascent = ascent(5L, "Группа В1", mountain(1L, "Гора М1"),
                LocalDateTime.of(2026, 6, 1, 8, 0),
                LocalDateTime.of(2026, 6, 3, 18, 0));
        when(ascents.findOverlapping(any(), any(), any())).thenReturn(List.of(ascent));
        when(participations.findClimbersOverlapping(any(), any(), any()))
                .thenReturn(List.of(climber(2L, "Петрова", "Мария"),
                        climber(1L, "Иванов", "Иван")));

        PeriodReport report = service.periodReport(
                LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 2));

        assertThat(report.ascents()).singleElement().satisfies(row -> {
            assertThat(row.id()).isEqualTo(5L);
            assertThat(row.groupName()).isEqualTo("Группа В1");
            assertThat(row.mountainName()).isEqualTo("Гора М1");
            assertThat(row.start()).isEqualTo(LocalDateTime.of(2026, 6, 1, 8, 0));
            assertThat(row.end()).isEqualTo(LocalDateTime.of(2026, 6, 3, 18, 0));
        });
        assertThat(report.climbers()).extracting(row -> row.fullName())
                .containsExactly("Иванов Иван Иванович", "Петрова Мария Ивановна");
        assertThat(report.climbers()).extracting(row -> row.phone())
                .containsOnly("+7 900 000-00-00");
    }

    @Test
    void periodReportUsesDayBoundsAndCurrentMomentForOpenAscents() {
        when(ascents.findOverlapping(any(), any(), any())).thenReturn(List.of());
        when(participations.findClimbersOverlapping(any(), any(), any())).thenReturn(List.of());

        service.periodReport(LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 10));

        ArgumentCaptor<LocalDateTime> lower = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> upper = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(ascents).findOverlapping(lower.capture(), upper.capture(), now.capture());

        assertThat(lower.getValue()).isEqualTo(LocalDateTime.of(2026, 6, 2, 0, 0));
        assertThat(upper.getValue()).isEqualTo(LocalDateTime.of(2026, 6, 11, 0, 0));
        assertThat(now.getValue()).isBetween(
                LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusMinutes(1));
    }

    @Test
    void periodReportRejectsNullDates() {
        assertThatThrownBy(() -> service.periodReport(null, LocalDate.of(2026, 6, 2)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("обе даты");
        assertThatThrownBy(() -> service.periodReport(LocalDate.of(2026, 6, 2), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("обе даты");
    }

    @Test
    void periodReportRejectsInvertedPeriod() {
        assertThatThrownBy(() -> service.periodReport(
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 2)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("позже");
    }

    @Test
    void climberStatsContainAllMountainsIncludingZeros() {
        MountainClimberCountRow m1Row = row(1L, 2);
        when(climbers.findById(1L)).thenReturn(Optional.of(climber(1L, "Иванов", "Иван")));
        when(participations.countCompletedAscentsByMountainForClimber(1L))
                .thenReturn(List.of(m1Row));
        when(mountains.findAllByOrderByNameAscIdAsc())
                .thenReturn(List.of(mountain(1L, "Гора М1"), mountain(2L, "Гора М2")));

        ClimberStats stats = service.climberStats(1L);

        assertThat(stats.climber().getFullName()).isEqualTo("Иванов Иван Иванович");
        assertThat(stats.mountains()).extracting(ClimberMountainCount::mountainName)
                .containsExactly("Гора М1", "Гора М2");
        assertThat(stats.mountains()).extracting(ClimberMountainCount::ascents)
                .containsExactly(2L, 0L);
    }

    @Test
    void climberStatsRejectUnknownClimber() {
        when(climbers.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.climberStats(99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найден");
    }

    @Test
    void mountainStatsSumDuplicateRowsAndFillZeros() {
        MountainClimberCountRow first = row(1L, 2);
        MountainClimberCountRow duplicate = row(1L, 1);
        MountainClimberCountRow second = row(2L, 3);
        when(participations.countClimbersByMountain())
                .thenReturn(List.of(first, duplicate, second));
        when(mountains.findAllByOrderByNameAscIdAsc())
                .thenReturn(List.of(mountain(1L, "Гора М1"),
                        mountain(2L, "Гора М2"), mountain(3L, "Гора М3")));

        List<MountainClimberCount> stats = service.mountainStats();

        assertThat(stats).extracting(MountainClimberCount::mountainName)
                .containsExactly("Гора М1", "Гора М2", "Гора М3");
        assertThat(stats).extracting(MountainClimberCount::climbers)
                .containsExactly(3L, 3L, 0L);
    }

    @Test
    void mountainStatsUseZeroForMountainsWithoutCompletedAscents() {
        when(participations.countClimbersByMountain()).thenReturn(List.of());
        when(mountains.findAllByOrderByNameAscIdAsc())
                .thenReturn(List.of(mountain(1L, "Гора М1")));

        assertThat(service.mountainStats())
                .extracting(MountainClimberCount::climbers)
                .containsExactly(0L);
    }

    private static MountainClimberCountRow row(long mountainId, long total) {
        MountainClimberCountRow row = org.mockito.Mockito.mock(MountainClimberCountRow.class);
        when(row.getMountainId()).thenReturn(mountainId);
        when(row.getTotal()).thenReturn(total);
        return row;
    }

    private static Ascent ascent(long id, String groupName, Mountain mountain,
                                 LocalDateTime start, LocalDateTime end) {
        Ascent ascent = new Ascent();
        ascent.setId(id);
        ascent.setGroupName(groupName);
        ascent.setMountain(mountain);
        ascent.setStartTime(start);
        ascent.setEndTime(end);
        return ascent;
    }

    private static Mountain mountain(long id, String name) {
        Mountain mountain = new Mountain();
        mountain.setId(id);
        mountain.setName(name);
        mountain.setHeight(1000);
        mountain.setCountry("Россия");
        mountain.setRegion("Кавказ");
        return mountain;
    }

    private static Climber climber(long id, String lastName, String firstName) {
        Climber climber = new Climber();
        climber.setId(id);
        climber.setLastName(lastName);
        climber.setFirstName(firstName);
        climber.setMiddleName("Иванов".equals(lastName) ? "Иванович" : "Ивановна");
        climber.setPhone("+7 900 000-00-00");
        climber.setAddress("г. Москва");
        return climber;
    }
}
