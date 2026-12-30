
package com.smartRoute.services;

import com.smartRoute.dto.energy.EnergyCalculationRequestDTO;
import com.smartRoute.dto.energy.EnergyCalculationResponseDTO;
import com.smartRoute.entity.vehicle;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.vehicleRepo;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnergyCalculationServiceTest {

    @Mock
    private vehicleRepo vehicleRepository;

    @InjectMocks
    private EnergyCalculationService energyCalculationService;

    private vehicle electricVehicle;
    private vehicle petrolVehicle;

    private Validator validator;

    @BeforeEach
    void setUp() {

        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();

        electricVehicle = new vehicle();
        electricVehicle.setId(1);
        electricVehicle.setName("Test EV");
        electricVehicle.setType(vehicleType.ELECTRIC);
        electricVehicle.setBatteryCapacityKwh(new BigDecimal("60"));
        electricVehicle.setEnergyConsumptionKwhPerKm(new BigDecimal("0.18"));

        petrolVehicle = new vehicle();
        petrolVehicle.setId(2);
        petrolVehicle.setName("Test Petrol Car");
        petrolVehicle.setType(vehicleType.PETROL);
        petrolVehicle.setFuelTankCapacityLitres(new BigDecimal("50"));
        petrolVehicle.setFuelConsumptionKmPerLitres(new BigDecimal("15"));
    }

    // 1. EV journey possible
    @Test
    void shouldCalculateElectricVehicleJourneySuccessfully() {

        when(vehicleRepository.findById(1))
                .thenReturn(Optional.of(electricVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("50"), new BigDecimal("100")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals("ELECTRIC", response.getVehicleType());
        assertEquals(new BigDecimal("30.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("18.00"), response.getRequiredEnergy());
        assertEquals(new BigDecimal("12.00"), response.getRemainingEnergy());
        assertEquals(new BigDecimal("166.67"), response.getReachableDistanceKm());
        assertTrue(response.isJourneyPossible());
        assertEquals("kWh", response.getEnergyUnit());
    }

    // 2. EV battery insufficient
    @Test
    void shouldDetectInsufficientElectricBattery() {

        when(vehicleRepository.findById(1))
                .thenReturn(Optional.of(electricVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("20"), new BigDecimal("100")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals(new BigDecimal("12.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("18.00"), response.getRequiredEnergy());
        assertEquals(new BigDecimal("0.00"), response.getRemainingEnergy());
        assertEquals(new BigDecimal("66.67"), response.getReachableDistanceKm());
        assertFalse(response.isJourneyPossible());
    }

    // 3. Petrol journey possible
    @Test
    void shouldCalculatePetrolVehicleJourneySuccessfully() {

        when(vehicleRepository.findById(2))
                .thenReturn(Optional.of(petrolVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        2, new BigDecimal("40"), new BigDecimal("200")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals("PETROL", response.getVehicleType());
        assertEquals(new BigDecimal("20.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("13.33"), response.getRequiredEnergy());
        assertEquals(new BigDecimal("6.67"), response.getRemainingEnergy());
        assertEquals(new BigDecimal("300.00"), response.getReachableDistanceKm());
        assertTrue(response.isJourneyPossible());
        assertEquals("litres", response.getEnergyUnit());
    }

    // 4. Petrol fuel insufficient
    @Test
    void shouldDetectInsufficientPetrolFuel() {

        when(vehicleRepository.findById(2))
                .thenReturn(Optional.of(petrolVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        2, new BigDecimal("20"), new BigDecimal("200")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals(new BigDecimal("10.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("13.33"), response.getRequiredEnergy());
        assertEquals(new BigDecimal("0.00"), response.getRemainingEnergy());
        assertEquals(new BigDecimal("150.00"), response.getReachableDistanceKm());
        assertFalse(response.isJourneyPossible());
    }

    // 5. Vehicle does not exist
    @Test
    void shouldThrowExceptionWhenVehicleDoesNotExist() {

        when(vehicleRepository.findById(99))
                .thenReturn(Optional.empty());

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        99, new BigDecimal("50"), new BigDecimal("100")
                );

        assertThrows(
                jakarta.persistence.EntityNotFoundException.class,
                () -> energyCalculationService.calculateEnergy(request)
        );
    }

    // 6. EV with zero battery
    @Test
    void shouldDetectZeroBattery() {

        when(vehicleRepository.findById(1))
                .thenReturn(Optional.of(electricVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, BigDecimal.ZERO, new BigDecimal("100")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals(new BigDecimal("0.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("0.00"), response.getRemainingEnergy());
        assertEquals(new BigDecimal("0.00"), response.getReachableDistanceKm());
        assertFalse(response.isJourneyPossible());
    }

    // 7. EV with full battery
    @Test
    void shouldCalculateFullBatteryCorrectly() {

        when(vehicleRepository.findById(1))
                .thenReturn(Optional.of(electricVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("100"), new BigDecimal("100")
                );

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        assertEquals(new BigDecimal("60.00"), response.getAvailableEnergy());
        assertEquals(new BigDecimal("18.00"), response.getRequiredEnergy());
        assertEquals(new BigDecimal("42.00"), response.getRemainingEnergy());
        assertTrue(response.isJourneyPossible());
    }

    // 8. Zero distance validation
    @Test
    void shouldRejectZeroDistance() {

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("50"), BigDecimal.ZERO
                );

        assertFalse(validator.validate(request).isEmpty());
        verifyNoInteractions(vehicleRepository);
    }

    // 9. Negative percentage validation
    @Test
    void shouldRejectNegativePercentage() {

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("-10"), new BigDecimal("100")
                );

        assertFalse(validator.validate(request).isEmpty());
        verifyNoInteractions(vehicleRepository);
    }

    // 10. Missing battery capacity
    @Test
    void shouldRejectMissingBatteryCapacity() {

        electricVehicle.setBatteryCapacityKwh(null);

        when(vehicleRepository.findById(1))
                .thenReturn(Optional.of(electricVehicle));

        EnergyCalculationRequestDTO request =
                new EnergyCalculationRequestDTO(
                        1, new BigDecimal("50"), new BigDecimal("100")
                );

        assertThrows(
                IllegalStateException.class,
                () -> energyCalculationService.calculateEnergy(request)
        );
    }
}
