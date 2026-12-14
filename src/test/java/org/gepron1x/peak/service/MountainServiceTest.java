package org.gepron1x.peak.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.AscentRepository;
import org.gepron1x.peak.repository.MountainRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MountainServiceTest {

    @Mock
    private MountainRepository mountains;

    @Mock
    private AscentRepository ascents;

    @InjectMocks
    private MountainService service;

    @Test
    void createsMountainAndTrimsTextFields() {
        when(mountains.existsByNameIgnoreCaseAndCountryIgnoreCaseAndRegionIgnoreCase(
                "Эльбрус", "Россия", "Кавказ")).thenReturn(false);
        when(mountains.save(any(Mountain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Mountain created = service.create("  Эльбрус  ", 5642, " Россия ", " Кавказ ");

        assertThat(created.getName()).isEqualTo("Эльбрус");
        assertThat(created.getHeight()).isEqualTo(5642);
        assertThat(created.getCountry()).isEqualTo("Россия");
        assertThat(created.getRegion()).isEqualTo("Кавказ");

        ArgumentCaptor<Mountain> saved = ArgumentCaptor.forClass(Mountain.class);
        verify(mountains).save(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Эльбрус");
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> service.create("   ", 5642, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("название");

        verify(mountains, never()).save(any());
    }

    @Test
    void rejectsNullHeight() {
        assertThatThrownBy(() -> service.create("Эльбрус", null, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Высота");
    }

    @Test
    void rejectsZeroHeight() {
        assertThatThrownBy(() -> service.create("Эльбрус", 0, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Высота");
    }

    @Test
    void rejectsBlankCountry() {
        assertThatThrownBy(() -> service.create("Эльбрус", 5642, " ", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("страну");
    }

    @Test
    void rejectsBlankRegion() {
        assertThatThrownBy(() -> service.create("Эльбрус", 5642, "Россия", "  "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("район");
    }

    @Test
    void rejectsDuplicateMountainIgnoringCase() {
        when(mountains.existsByNameIgnoreCaseAndCountryIgnoreCaseAndRegionIgnoreCase(
                "эльбрус", "россия", "кавказ")).thenReturn(true);

        assertThatThrownBy(() -> service.create("эльбрус", 5642, "россия", "кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже существует");
    }

    @Test
    void rejectsUpdateWhenMountainHasAscents() {
        Mountain mountain = mountain(1L, "Гора М1");
        when(mountains.findById(1L)).thenReturn(Optional.of(mountain));
        when(ascents.existsByMountainId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, "Новое имя", 6000, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("запрещено");

        assertThat(mountain.getName()).isEqualTo("Гора М1");
    }

    @Test
    void updatesMountainWithoutAscents() {
        Mountain mountain = mountain(3L, "Гора М3");
        when(mountains.findById(3L)).thenReturn(Optional.of(mountain));
        when(ascents.existsByMountainId(3L)).thenReturn(false);
        when(mountains.existsByNameIgnoreCaseAndCountryIgnoreCaseAndRegionIgnoreCaseAndIdNot(
                "Гора М3 новая", "Россия", "Урал", 3L)).thenReturn(false);

        Mountain updated = service.update(3L, " Гора М3 новая ", 3100, "Россия", "Урал");

        assertThat(updated.getName()).isEqualTo("Гора М3 новая");
        assertThat(updated.getHeight()).isEqualTo(3100);
        assertThat(updated.getRegion()).isEqualTo("Урал");
    }

    @Test
    void rejectsUpdateToDuplicateMountain() {
        Mountain mountain = mountain(3L, "Гора М3");
        when(mountains.findById(3L)).thenReturn(Optional.of(mountain));
        when(ascents.existsByMountainId(3L)).thenReturn(false);
        when(mountains.existsByNameIgnoreCaseAndCountryIgnoreCaseAndRegionIgnoreCaseAndIdNot(
                "Гора М1", "Россия", "Кавказ", 3L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(3L, "Гора М1", 5642, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже существует");
    }

    @Test
    void rejectsUnknownMountain() {
        when(mountains.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найдена");
    }

    @Test
    void delegatesAscentsExistenceCheck() {
        when(ascents.existsByMountainId(1L)).thenReturn(true);

        assertThat(service.hasAscents(1L)).isTrue();
    }

    @Test
    void returnsMountainsFromRepositoryInGivenOrder() {
        List<Mountain> expected = List.of(mountain(1L, "Гора М1"), mountain(2L, "Гора М2"));
        when(mountains.findAllByOrderByNameAscIdAsc()).thenReturn(expected);

        assertThat(service.findAll()).containsExactlyElementsOf(expected);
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
}
