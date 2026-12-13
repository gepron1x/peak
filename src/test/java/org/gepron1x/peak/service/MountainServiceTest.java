package org.gepron1x.peak.service;

import org.gepron1x.peak.domain.Mountain;
import org.gepron1x.peak.repository.AscentRepository;
import org.gepron1x.peak.repository.MountainRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MountainServiceTest {

    private final MountainRepository mountains = mock(MountainRepository.class);
    private final AscentRepository ascents = mock(AscentRepository.class);
    private final MountainService service = new MountainService(mountains, ascents);

    @Test
    void rejectsZeroHeight() {
        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.create("Эльбрус", 0, "Россия", "Кавказ")
        );

        assertEquals("Высота должна быть положительным числом метров",
                exception.getMessage());
        verifyNoInteractions(mountains, ascents);
    }

    @Test
    void savesMountainWithValidHeight() {
        when(mountains.save(any(Mountain.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, Mountain.class));

        Mountain result = service.create("Эльбрус", 5642, "Россия", "Кавказ");

        ArgumentCaptor<Mountain> savedMountain = ArgumentCaptor.forClass(Mountain.class);
        verify(mountains).save(savedMountain.capture());

        Mountain mountain = savedMountain.getValue();
        assertEquals("Эльбрус", mountain.getName());
        assertEquals(Integer.valueOf(5642), mountain.getHeight());
        assertEquals("Россия", mountain.getCountry());
        assertEquals("Кавказ", mountain.getRegion());
        assertSame(mountain, result);
    }
}