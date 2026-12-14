package org.gepron1x.peak.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.gepron1x.peak.domain.Climber;
import org.gepron1x.peak.repository.ClimberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClimberServiceTest {

    @Mock
    private ClimberRepository climbers;

    @InjectMocks
    private ClimberService service;

    @Test
    void createsClimberAndTrimsAllFields() {
        when(climbers.save(any(Climber.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Climber created = service.create(
                "  Иванов ", " Иван", " Иванович  ", " +7 (900) 111-22-33 ", " г. Москва ");

        assertThat(created.getLastName()).isEqualTo("Иванов");
        assertThat(created.getFirstName()).isEqualTo("Иван");
        assertThat(created.getMiddleName()).isEqualTo("Иванович");
        assertThat(created.getPhone()).isEqualTo("+7 (900) 111-22-33");
        assertThat(created.getAddress()).isEqualTo("г. Москва");
        assertThat(created.getFullName()).isEqualTo("Иванов Иван Иванович");

        ArgumentCaptor<Climber> saved = ArgumentCaptor.forClass(Climber.class);
        verify(climbers).save(saved.capture());
        assertThat(saved.getValue().getPhone()).isEqualTo("+7 (900) 111-22-33");
    }

    @Test
    void rejectsBlankLastName() {
        assertThatThrownBy(() -> service.create(
                " ", "Иван", "Иванович", "+7 900 000-00-00", "г. Москва"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("фамилию");

        verify(climbers, never()).save(any());
    }

    @Test
    void rejectsBlankFirstName() {
        assertThatThrownBy(() -> service.create(
                "Иванов", "", "Иванович", "+7 900 000-00-00", "г. Москва"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("имя");
    }

    @Test
    void rejectsBlankMiddleName() {
        assertThatThrownBy(() -> service.create(
                "Иванов", "Иван", "  ", "+7 900 000-00-00", "г. Москва"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("отчество");
    }

    @Test
    void rejectsBlankPhone() {
        assertThatThrownBy(() -> service.create(
                "Иванов", "Иван", "Иванович", " ", "г. Москва"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("телефон");
    }

    @Test
    void rejectsBlankAddress() {
        assertThatThrownBy(() -> service.create(
                "Иванов", "Иван", "Иванович", "+7 900 000-00-00", "  "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("адрес");
    }

    @Test
    void rejectsUnknownClimber() {
        when(climbers.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найден");
    }

    @Test
    void returnsClimbersFromRepositoryInGivenOrder() {
        List<Climber> expected = List.of(climber(1L, "Иванов"), climber(2L, "Петрова"));
        when(climbers.findAllByOrderByLastNameAscFirstNameAscMiddleNameAscIdAsc())
                .thenReturn(expected);

        assertThat(service.findAll()).containsExactlyElementsOf(expected);
    }

    private static Climber climber(long id, String lastName) {
        Climber climber = new Climber();
        climber.setId(id);
        climber.setLastName(lastName);
        climber.setFirstName("Имя");
        climber.setMiddleName("Отчество");
        climber.setPhone("+7 900 000-00-00");
        climber.setAddress("г. Москва");
        return climber;
    }
}
