package lk.acpt.clamEase_Backend.service.impl;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lk.acpt.clamEase_Backend.dto.request.PolicyRequestDto;
import lk.acpt.clamEase_Backend.dto.request.VehicleRequestDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyImportResponseDto;
import lk.acpt.clamEase_Backend.dto.response.PolicyImportResponseDto.RowError;
import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.AddOn;
import lk.acpt.clamEase_Backend.entity.enums.CoverType;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.VehicleType;
import lk.acpt.clamEase_Backend.exception.ApiException;
import lk.acpt.clamEase_Backend.exception.BadRequestException;
import lk.acpt.clamEase_Backend.repo.UserRepo;
import lk.acpt.clamEase_Backend.service.PolicyImportService;
import lk.acpt.clamEase_Backend.service.PolicyService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class PolicyImportServiceImpl implements PolicyImportService {

    private static final int MAX_ROWS = 1000;
    private static final List<String> COLUMNS = List.of("policyNumber", "policyholderNic", "registrationNo", "make",
            "model", "year", "vehicleType", "chassisNo", "engineNo", "coverType", "addOns", "coverAmountLkr",
            "excessLkr", "validFrom", "validTo");
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true).setTrim(true)
            .setIgnoreEmptyLines(true).get();

    private final PolicyService policyService;
    private final UserRepo userRepo;
    private final Validator validator;

    @Override
    @Transactional
    public PolicyImportResponseDto importCsv(MultipartFile file) {
        List<CSVRecord> records = read(file);
        List<RowError> errors = new ArrayList<>();
        for (CSVRecord record : records) {
            long row = record.getRecordNumber() + 1;
            importRow(record).forEach((field, message) -> errors.add(new RowError(row, field, message)));
        }
        if (errors.isEmpty()) {
            return new PolicyImportResponseDto(records.size(), records.size(), errors);
        }
        // Good rows were saved along the way, so that clashes within the file are found. Undo them.
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        return new PolicyImportResponseDto(records.size(), 0, errors);
    }

    private static List<CSVRecord> read(MultipartFile file) {
        try {
            String text = new String(file.getBytes(), StandardCharsets.UTF_8);
            // Excel starts UTF-8 files with an invisible marker
            if (text.startsWith("\uFEFF")) {
                text = text.substring(1);
            }
            try (CSVParser parser = CSVParser.parse(text, FORMAT)) {
                List<String> missing = COLUMNS.stream().filter(c -> !parser.getHeaderMap().containsKey(c)).toList();
                if (!missing.isEmpty()) {
                    throw new BadRequestException("The file is missing these columns: " + String.join(", ", missing));
                }
                List<CSVRecord> records = parser.getRecords();
                if (records.isEmpty()) {
                    throw new BadRequestException("The file has no policies");
                }
                if (records.size() > MAX_ROWS) {
                    throw new BadRequestException("Import up to " + MAX_ROWS + " policies at a time");
                }
                return records;
            }
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException ex) {
            throw new BadRequestException("The file could not be read as CSV");
        }
    }

    /** Saves one row. Returns its problems by column name, or an empty map. */
    private Map<String, String> importRow(CSVRecord record) {
        Map<String, String> errors = new LinkedHashMap<>();
        PolicyRequestDto request = toRequest(record, errors);
        for (ConstraintViolation<PolicyRequestDto> violation : validator.validate(request)) {
            errors.putIfAbsent(column(violation.getPropertyPath().toString()), violation.getMessage());
        }
        if (errors.isEmpty()) {
            try {
                policyService.create(request);
            } catch (ApiException ex) {
                if (ex.getErrors() == null) {
                    throw ex;
                }
                ex.getErrors().forEach((field, message) -> errors.put(column(field), message));
            }
        }
        return errors;
    }

    private PolicyRequestDto toRequest(CSVRecord record, Map<String, String> errors) {
        VehicleRequestDto vehicle = new VehicleRequestDto();
        vehicle.setRegistrationNo(value(record, "registrationNo"));
        vehicle.setMake(value(record, "make"));
        vehicle.setModel(value(record, "model"));
        vehicle.setYear(parse(record, "year", Integer::valueOf, "Enter a year like 2018", errors));
        vehicle.setVehicleType(parse(record, "vehicleType", v -> VehicleType.valueOf(code(v)),
                "Use one of " + List.of(VehicleType.values()), errors));
        vehicle.setChassisNo(value(record, "chassisNo"));
        vehicle.setEngineNo(value(record, "engineNo"));

        PolicyRequestDto request = new PolicyRequestDto();
        request.setPolicyNumber(value(record, "policyNumber"));
        request.setPolicyholderId(parse(record, "policyholderNic", this::policyholderId,
                "No policyholder has this NIC", errors));
        request.setVehicle(vehicle);
        request.setCoverType(parse(record, "coverType", v -> CoverType.valueOf(code(v)),
                "Use one of " + List.of(CoverType.values()), errors));
        request.setAddOns(parse(record, "addOns", PolicyImportServiceImpl::addOns,
                "Separate add-ons with | and use only " + List.of(AddOn.values()), errors));
        request.setCoverAmountLkr(parse(record, "coverAmountLkr", BigDecimal::new, "Enter a number only", errors));
        request.setExcessLkr(parse(record, "excessLkr", BigDecimal::new, "Enter a number only", errors));
        request.setValidFrom(parse(record, "validFrom", LocalDate::parse, "Use the format 2026-12-31", errors));
        request.setValidTo(parse(record, "validTo", LocalDate::parse, "Use the format 2026-12-31", errors));
        return request;
    }

    private Long policyholderId(String nic) {
        return userRepo.findByNic(nic.toUpperCase(Locale.ROOT))
                .filter(u -> u.getRole() == Role.POLICYHOLDER)
                .map(User::getId)
                .orElseThrow(IllegalArgumentException::new);
    }

    private static Set<AddOn> addOns(String value) {
        Set<AddOn> addOns = new HashSet<>();
        for (String part : value.split("\\|")) {
            addOns.add(AddOn.valueOf(code(part)));
        }
        return addOns;
    }

    /** Returns null for an empty cell, and also when the value is wrong, after noting the error. */
    private static <T> T parse(CSVRecord record, String column, Function<String, T> parser, String message,
                               Map<String, String> errors) {
        String value = value(record, column);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return parser.apply(value);
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            errors.put(column, message);
            return null;
        }
    }

    private static String value(CSVRecord record, String column) {
        return record.isSet(column) ? record.get(column) : "";
    }

    /** Accepts "three wheeler" for THREE_WHEELER. */
    private static String code(String value) {
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("[ -]+", "_");
    }

    /** Turns a request field such as vehicle.make into its column name. */
    private static String column(String field) {
        return field.equals("policyholderId") ? "policyholderNic" : field.substring(field.lastIndexOf('.') + 1);
    }
}
