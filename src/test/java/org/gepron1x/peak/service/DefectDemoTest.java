package org.gepron1x.peak.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.AscentRepository;
import org.gepron1x.peak.repository.MountainRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


@Tag("demo")
@ExtendWith(MockitoExtension.class)
class DefectDemoTest {

    @Mock
    private MountainRepository mountains;

    @Mock
    private AscentRepository ascents;

    @InjectMocks
    private MountainService service;

    @Test
    void rejectsMountainNameLongerThan150Characters() {
        String tooLongName = "Г".repeat(151);
        when(mountains.existsByNameIgnoreCaseAndCountryIgnoreCaseAndRegionIgnoreCase(
                anyString(), anyString(), anyString())).thenReturn(false);
        when(mountains.save(any(Mountain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThatThrownBy(() -> service.create(tooLongName, 1000, "Россия", "Кавказ"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("150");
    }
}
