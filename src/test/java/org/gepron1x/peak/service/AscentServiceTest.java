package org.gepron1x.peak.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.gepron1x.peak.domain.Ascent;
import org.gepron1x.peak.domain.Climber;
import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.AscentRepository;
import org.gepron1x.peak.repository.ClimberRepository;
import org.gepron1x.peak.repository.MountainRepository;
import org.gepron1x.peak.service.dto.AscentDetails;
import org.gepron1x.peak.service.dto.AscentSummary;
import org.gepron1x.peak.service.dto.MountainAscents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AscentServiceTest {

    private static final LocalDateTime START = LocalDateTime.now().minusDays(10).withHour(8);

    @Mock
    private AscentRepository ascents;

    @Mock
    private MountainRepository mountains;

    @Mock
    private ClimberRepository climbers;

    @InjectMocks
    private AscentService service;

    @Test
    void createsAscentAndTrimsGroupName() {
        Mountain mountain = mountain(1L, "Гора М1");
        when(mountains.findById(1L)).thenReturn(Optional.of(mountain));
        when(ascents.save(any(Ascent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Ascent created = service.create("  Группа В1  ", 1L, START);

        assertThat(created.getGroupName()).isEqualTo("Группа В1");
        assertThat(created.getMountain()).isSameAs(mountain);
        assertThat(created.getStartTime()).isEqualTo(START);
        assertThat(created.getEndTime()).isNull();
        assertThat(created.getParticipations()).isEmpty();
    }

    @Test
    void rejectsBlankGroupName() {
        assertThatThrownBy(() -> service.create("   ", 1L, START))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("название группы");

        verify(ascents, never()).save(any());
    }

    @Test
    void rejectsMissingMountain() {
        assertThatThrownBy(() -> service.create("Группа", null, START))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Выберите гору");
    }

    @Test
    void rejectsMissingStartTime() {
        assertThatThrownBy(() -> service.create("Группа", 1L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Укажите дату и время начала");
    }

    @Test
    void rejectsFutureStartTime() {
        assertThatThrownBy(() -> service.create("Группа", 1L, LocalDateTime.now().plusHours(1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("будущем");
    }

    @Test
    void rejectsUnknownMountain() {
        when(mountains.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create("Группа", 99L, START))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("гора не найдена");
    }

    @Test
    void finishesAscent() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findById(10L)).thenReturn(Optional.of(ascent));

        service.finish(10L, START.plusDays(2).withHour(18));

        assertThat(ascent.getEndTime()).isEqualTo(START.plusDays(2).withHour(18));
        assertThat(ascent.isCompleted()).isTrue();
    }

    @Test
    void rejectsMissingEndTime() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findById(10L)).thenReturn(Optional.of(ascent));

        assertThatThrownBy(() -> service.finish(10L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Укажите дату и время окончания");
    }

    @Test
    void rejectsFinishWhenAlreadyCompleted() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        ascent.setEndTime(START.plusDays(1));
        when(ascents.findById(10L)).thenReturn(Optional.of(ascent));

        assertThatThrownBy(() -> service.finish(10L, START.plusDays(2)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже завершено");
    }

    @Test
    void rejectsEndBeforeStart() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findById(10L)).thenReturn(Optional.of(ascent));

        assertThatThrownBy(() -> service.finish(10L, START.minusHours(1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("раньше");
    }

    @Test
    void rejectsFutureEnd() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findById(10L)).thenReturn(Optional.of(ascent));

        assertThatThrownBy(() -> service.finish(10L, LocalDateTime.now().plusDays(1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("будущем");
    }

    @Test
    void addsParticipantToAscent() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        Climber climber = climber(1L, "Иванов", "Иван");
        when(ascents.findByIdWithParticipants(10L)).thenReturn(Optional.of(ascent));
        when(climbers.findById(1L)).thenReturn(Optional.of(climber));

        service.addParticipant(10L, 1L);

        assertThat(ascent.getParticipations()).hasSize(1);
        assertThat(ascent.getParticipations().getFirst().getClimber()).isSameAs(climber);
    }

    @Test
    void rejectsDuplicateParticipant() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        Climber climber = climber(2L, "Петрова", "Мария");
        ascent.addParticipant(climber);
        when(ascents.findByIdWithParticipants(10L)).thenReturn(Optional.of(ascent));
        when(climbers.findById(2L)).thenReturn(Optional.of(climber));

        assertThatThrownBy(() -> service.addParticipant(10L, 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже включен");

        assertThat(ascent.getParticipations()).hasSize(1);
    }

    @Test
    void rejectsMissingClimberId() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findByIdWithParticipants(10L)).thenReturn(Optional.of(ascent));

        assertThatThrownBy(() -> service.addParticipant(10L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Выберите альпиниста");
    }

    @Test
    void rejectsUnknownClimber() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        when(ascents.findByIdWithParticipants(10L)).thenReturn(Optional.of(ascent));
        when(climbers.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addParticipant(10L, 99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найден");
    }

    @Test
    void returnsDetailsWithParticipantsSortedByFullName() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        ascent.setEndTime(START.plusDays(2));
        ascent.addParticipant(climber(2L, "Петрова", "Мария"));
        ascent.addParticipant(climber(1L, "Иванов", "Иван"));
        when(ascents.findByIdWithParticipants(10L)).thenReturn(Optional.of(ascent));

        AscentDetails details = service.getDetails(10L);

        assertThat(details.id()).isEqualTo(10L);
        assertThat(details.groupName()).isEqualTo("Группа В1");
        assertThat(details.mountainName()).isEqualTo("Гора М1");
        assertThat(details.participants())
                .extracting(participant -> participant.fullName())
                .containsExactly("Иванов Иван Иванович", "Петрова Мария Ивановна");
    }

    @Test
    void rejectsUnknownAscentDetails() {
        when(ascents.findByIdWithParticipants(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetails(99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найдено");
    }

    @Test
    void returnsAscentsOfMountainInRepositoryOrder() {
        Mountain mountain = mountain(1L, "Гора М1");
        Ascent second = ascent(2L, mountain, START.plusDays(5));
        Ascent first = ascent(1L, mountain, START);
        when(mountains.findById(1L)).thenReturn(Optional.of(mountain));
        when(ascents.findByMountainWithParticipants(1L)).thenReturn(List.of(first, second));

        MountainAscents result = service.getMountainAscents(1L);

        assertThat(result.mountain()).isSameAs(mountain);
        assertThat(result.ascents()).extracting(details -> details.id())
                .containsExactly(1L, 2L);
    }

    @Test
    void rejectsUnknownMountainForAscentsPage() {
        when(mountains.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMountainAscents(99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Гора не найдена");
    }

    @Test
    void mapsAscentListWithParticipantCount() {
        Ascent ascent = ascent(10L, mountain(1L, "Гора М1"), START);
        ascent.setEndTime(START.plusDays(1));
        ascent.addParticipant(climber(1L, "Иванов", "Иван"));
        ascent.addParticipant(climber(2L, "Петрова", "Мария"));
        when(ascents.findAllForList()).thenReturn(List.of(ascent));

        List<AscentSummary> summaries = service.findAll();

        verify(ascents).findAllForList();
        assertThat(summaries).singleElement().satisfies(summary -> {
            assertThat(summary.id()).isEqualTo(10L);
            assertThat(summary.groupName()).isEqualTo("Группа В1");
            assertThat(summary.mountainName()).isEqualTo("Гора М1");
            assertThat(summary.participantCount()).isEqualTo(2);
        });
    }

    private static Ascent ascent(long id, Mountain mountain, LocalDateTime start) {
        Ascent ascent = new Ascent();
        ascent.setId(id);
        ascent.setGroupName("Группа В1");
        ascent.setMountain(mountain);
        ascent.setStartTime(start);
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
