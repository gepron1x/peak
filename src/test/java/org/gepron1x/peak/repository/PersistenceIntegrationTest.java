package org.gepron1x.peak.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.gepron1x.peak.domain.Ascent;
import org.gepron1x.peak.domain.Climber;
import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.ParticipationRepository.MountainClimberCountRow;
import org.gepron1x.peak.service.AscentService;
import org.gepron1x.peak.service.ClimberService;
import org.gepron1x.peak.service.MountainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class PersistenceIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MountainService mountainService;

    @Autowired
    private ClimberService climberService;

    @Autowired
    private AscentService ascentService;

    @Autowired
    private AscentRepository ascents;

    @Autowired
    private ParticipationRepository participations;

    private Mountain m1;
    private Mountain m2;
    private Climber a;
    private Climber b;
    private LocalDateTime base;

    @BeforeEach
    void setUp() {
        base = LocalDateTime.now().minusDays(20).withHour(10).withMinute(0)
                .withSecond(0).withNano(0);
        m1 = mountainService.create("Гора М1", 5642, "Россия", "Кавказ");
        m2 = mountainService.create("Гора М2", 4506, "Россия", "Алтай");
        a = climberService.create("Иванов", "Иван", "Иванович",
                "+7 (900) 111-22-33", "г. Москва");
        b = climberService.create("Петрова", "Мария", "Сергеевна",
                "+7 (900) 222-33-44", "г. Москва");
    }

    @Test
    void duplicateParticipationIsRejectedByPrimaryKey() {
        Ascent ascent = ascentService.create("Группа В1", m1.getId(), base);
        ascentService.addParticipant(ascent.getId(), a.getId());
        entityManager.flush();

        assertThatThrownBy(() -> jdbc.update(
                "insert into participation (ascent_id, climber_id) values (?, ?)",
                ascent.getId(), a.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingAscentRemovesItsParticipations() {
        Ascent ascent = ascentService.create("Группа В1", m1.getId(), base);
        ascentService.addParticipant(ascent.getId(), a.getId());
        ascentService.addParticipant(ascent.getId(), b.getId());
        entityManager.flush();

        assertThat(participationCount(ascent.getId())).isEqualTo(2);

        ascents.delete(ascent);
        ascents.flush();

        assertThat(participationCount(ascent.getId())).isZero();
    }

    @Test
    void overlapQueryIncludesAscentTouchingLowerBound() {
        Ascent completed = ascentService.create("Группа В1", m1.getId(), base);
        ascentService.finish(completed.getId(), base.plusHours(2));
        entityManager.flush();

        List<Ascent> result = ascents.findOverlapping(
                base.plusHours(2), base.plusDays(1), LocalDateTime.now());

        assertThat(result).extracting(Ascent::getGroupName).containsExactly("Группа В1");
    }

    @Test
    void overlapQueryExcludesAscentStartingExactlyAtUpperBound() {
        ascentService.create("Группа В1", m1.getId(), base);
        entityManager.flush();

        List<Ascent> result = ascents.findOverlapping(
                base.minusDays(1), base, LocalDateTime.now());

        assertThat(result).isEmpty();
    }

    @Test
    void unfinishedAscentOverlapsPeriodUntilCurrentMoment() {
        ascentService.create("Группа В1", m1.getId(), base);
        entityManager.flush();

        List<Ascent> result = ascents.findOverlapping(
                base.plusDays(1), base.plusDays(2), LocalDateTime.now());

        assertThat(result).extracting(Ascent::getGroupName).containsExactly("Группа В1");
    }

    @Test
    void mountainClimberCountsIgnoreUnfinishedAscents() {
        Ascent completed = ascentService.create("Группа В1", m1.getId(), base);
        ascentService.addParticipant(completed.getId(), a.getId());
        ascentService.addParticipant(completed.getId(), b.getId());
        ascentService.finish(completed.getId(), base.plusHours(2));

        Ascent unfinished = ascentService.create("Группа В2", m1.getId(), base.plusDays(1));
        ascentService.addParticipant(unfinished.getId(), a.getId());
        entityManager.flush();

        Map<Long, Long> counts = participations.countClimbersByMountain().stream()
                .collect(Collectors.toMap(
                        MountainClimberCountRow::getMountainId, MountainClimberCountRow::getTotal));

        assertThat(counts).containsEntry(m1.getId(), 2L);
        assertThat(counts).doesNotContainKey(m2.getId());
    }

    @Test
    void climberCompletedAscentsAreCountedPerMountain() {
        Ascent first = ascentService.create("Группа В1", m1.getId(), base);
        ascentService.addParticipant(first.getId(), a.getId());
        ascentService.finish(first.getId(), base.plusHours(2));

        Ascent second = ascentService.create("Группа В2", m1.getId(), base.plusDays(2));
        ascentService.addParticipant(second.getId(), a.getId());
        ascentService.finish(second.getId(), base.plusDays(2).plusHours(2));

        Ascent other = ascentService.create("Группа В3", m2.getId(), base.plusDays(3));
        ascentService.addParticipant(other.getId(), a.getId());
        ascentService.finish(other.getId(), base.plusDays(3).plusHours(2));
        entityManager.flush();

        Map<Long, Long> counts = participations
                .countCompletedAscentsByMountainForClimber(a.getId()).stream()
                .collect(Collectors.toMap(
                        MountainClimberCountRow::getMountainId, MountainClimberCountRow::getTotal));

        assertThat(counts).containsEntry(m1.getId(), 2L).containsEntry(m2.getId(), 1L);
    }

    @Test
    void ascentEndBeforeStartIsRejectedByServiceAndLeavesDataUnchanged() {
        Ascent ascent = ascentService.create("Группа В1", m1.getId(), base);

        assertThatThrownBy(() -> ascentService.finish(ascent.getId(), base.minusHours(1)))
                .hasMessageContaining("раньше");

        assertThat(ascents.findById(ascent.getId()).orElseThrow().getEndTime()).isNull();
    }

    private int participationCount(Long ascentId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from participation where ascent_id = ?", Integer.class, ascentId);
        return count == null ? 0 : count;
    }
}
