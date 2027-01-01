package com.smartRoute.services;

import com.smartRoute.Exceptions.ResourceNotFoundException;
import com.smartRoute.dto.*;
import com.smartRoute.entity.*;
import com.smartRoute.repository.*;
import jakarta.transaction.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class vehicleService {
    private final vehicleRepo vehicle_Repo;

    public vehicleService(vehicleRepo vehicle_Repo) {
        this.vehicle_Repo = vehicle_Repo;
    }

    private vehicle requireVehicle(int id) {
        return vehicle_Repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with ID: " + id));
    }

    @Transactional
    public void deleteVehicle(int id) {
        vehicle_Repo.delete(requireVehicle(id));
    }

    @Transactional
    public vehicleResponse updateVehicle(int id, vehicleRequest request) {
        vehicle existing = requireVehicle(id);
        validateVehicle(request);
        mapRequestToEntity(request, existing);
        return mapToResponse(vehicle_Repo.save(existing));
    }

    @Transactional
    public vehicleResponse createVehicle(vehicleRequest request) {
        validateVehicle(request);
        vehicle created = new vehicle();
        mapRequestToEntity(request, created);
        return mapToResponse(vehicle_Repo.save(created));
    }

    private vehicleResponse mapToResponse(vehicle savedVehicle) {
        return new vehicleResponse(
                savedVehicle.getId(),
                savedVehicle.getName(),
                savedVehicle.getType(),
                savedVehicle.getBatteryCapacityKwh(),
                savedVehicle.getEnergyConsumptionKwhPerKm(),
                savedVehicle.getFuelTankCapacityLitres(),
                savedVehicle.getFuelConsumptionKmPerLitres(),
                savedVehicle.getFuelType()
        );
    }

    public List<vehicleResponse> getAllVehicles() {

        List<vehicle> vehicles = vehicle_Repo.findAll();

        return vehicles.stream()
                .map(this::mapToResponse)
                .toList();
    }

    private void validateVehicle(vehicleRequest request) {

        //Optional checks - cross verification
        if(request.getType() == null) {
            throw new IllegalArgumentException("Vehicle is required");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            throw new IllegalArgumentException("Vehicle name is required");
        }
        if(isNegative(request.getBatteryCapacityKwh()) ||
                isNegative(request.getFuelTankCapacityLitres()) ||
                isNegative(request.getEnergyConsumptionKwhPerKm()) ||
                isNegative(request.getFuelConsumptionKmPerLitre())) {
            throw  new IllegalArgumentException("Vehicle Specifications can't be negative");
        }

        // for EV - we reject petrol values
        if (vehicleType.isElectric(request.getType())){
            if (request.getBatteryCapacityKwh() == null || request.getBatteryCapacityKwh().compareTo(BigDecimal.ZERO) <= 0){
                throw new IllegalArgumentException("Battery Capacity must be greater than 0");
            }
            if (request.getEnergyConsumptionKwhPerKm() == null ||
                    request.getEnergyConsumptionKwhPerKm().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Energy consumption must be greater than zero");
            }
            if (hasPositiveValue(request.getFuelTankCapacityLitres()) ||
                    hasPositiveValue(request.getFuelConsumptionKmPerLitre()) ||
                    (request.getFuelType() != null && !request.getFuelType().isBlank())) {
                throw new IllegalArgumentException("Electric vehicles cannot have fuel specifications");
            }
        }

        //for petrol - we reject ev values
        if (request.getType() == vehicleType.PETROL) {
            if (request.getFuelTankCapacityLitres() == null || request.getFuelTankCapacityLitres().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Fuel Tank Capacity must be greater than 0");
            }
            if (request.getFuelConsumptionKmPerLitre() == null || request.getFuelConsumptionKmPerLitre().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Fuel Consumption Km must be greater than 0");
            }
            if (request.getFuelType() == null || request.getFuelType().isBlank()) {
                throw new IllegalArgumentException("Fuel type is required");
            }
            if (hasPositiveValue(request.getBatteryCapacityKwh()) || hasPositiveValue(request.getEnergyConsumptionKwhPerKm())){
                throw new IllegalArgumentException("Petrol vehicles cannot have battery specifications");
            }
        }

    }

    private boolean isNegative(BigDecimal value) {
        return value != null &&
                value.compareTo(BigDecimal.ZERO) < 0;
    }

    private boolean hasPositiveValue(BigDecimal value) {
        return value != null &&
                value.compareTo(BigDecimal.ZERO) > 0;
    }

    private void mapRequestToEntity(vehicleRequest request, vehicle vehicle) {
        // that's why we use getters in request
        vehicle.setName(request.getName().strip());
        vehicle.setType(vehicleType.isElectric(request.getType()) ? vehicleType.EV : request.getType());

        vehicle.setBatteryCapacityKwh(request.getBatteryCapacityKwh());
        vehicle.setEnergyConsumptionKwhPerKm(
                request.getEnergyConsumptionKwhPerKm()
        );

        vehicle.setFuelTankCapacityLitres(request.getFuelTankCapacityLitres());
        vehicle.setFuelConsumptionKmPerLitres(request.getFuelConsumptionKmPerLitre());
        vehicle.setFuelType(request.getFuelType());
    }

    public vehicleResponse findVehicleByID(int id) {
        return mapToResponse(requireVehicle(id));
    }
}
