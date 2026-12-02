package webattendance.presentation;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import webattendance.schedule.application.ScheduleConflictException;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.schedule.presentation.WorkScheduleController;
import webattendance.worker.application.WorkerNotFoundException;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;
import webattendance.worker.presentation.WorkerController;

class WorkerScheduleHttpTest {
    private static final String WORKERS = "/api/v1/workers";
    private final Worker worker = new Worker(UUID.randomUUID(), "Ana", "Ejemplo", WorkerType.ADMINISTRATIVE,
            "00123456", true, null);
    private final String workerUrl = WORKERS + "/" + worker.id();
    private final String scheduleUrl = workerUrl + "/schedule";
    private final LocalDate day = LocalDate.of(2026, 12, 1);
    private final WorkSchedule schedule = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0), 5);
    private final WorkerService workers = mock(WorkerService.class);
    private final WorkScheduleService schedules = mock(WorkScheduleService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new WorkerController(workers), new WorkScheduleController(schedules))
            .setControllerAdvice(new ApiErrors())
            .build();

    @Test
    void registrationListsTheGeneratedIdAndDniWithoutCredentials() throws Exception {
        when(workers.register("Ana", "Ejemplo", WorkerType.ADMINISTRATIVE, "00123456", null)).thenReturn(worker);
        when(workers.list()).thenReturn(List.of(worker));
        when(workers.find(worker.id())).thenReturn(worker);

        mvc.perform(post(WORKERS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstNames":"Ana","lastNames":"Ejemplo","type":"ADMINISTRATIVE","dni":"00123456"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", workerUrl))
                .andExpect(jsonPath("$.initialPassword").doesNotExist())
                .andExpect(jsonPath("$.dni").value("00123456"));
        mvc.perform(get(WORKERS)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(worker.id().toString()));
        mvc.perform(get(workerUrl)).andExpect(status().isOk()).andExpect(jsonPath("$.firstNames").value("Ana"));
    }

    @Test
    void invalidAndMissingWorkersProduceProblemDetails() throws Exception {
        when(workers.find(worker.id())).thenThrow(new WorkerNotFoundException());
        mvc.perform(post(WORKERS).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstNames":" ","lastNames":"Ejemplo","type":"TEACHER","dni":"123"}
                        """))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(get(workerUrl)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void assignsReadsAndListsIndividualScheduleVersions() throws Exception {
        var version = new WorkScheduleVersion(UUID.randomUUID(), worker.id(), schedule, day, false);
        when(schedules.assign(worker.id(), schedule, day)).thenReturn(version);
        when(schedules.current(worker.id())).thenReturn(version);
        when(schedules.history(worker.id())).thenReturn(List.of(version));

        mvc.perform(put(scheduleUrl).contentType(MediaType.APPLICATION_JSON).content(scheduleJson("08:00")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(version.id().toString()));
        mvc.perform(get(scheduleUrl)).andExpect(status().isOk()).andExpect(jsonPath("$.startTime").value("08:00"));
        mvc.perform(get(scheduleUrl + "/history")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].toleranceMinutes").value(5));
    }

    @Test
    void scheduleErrorsDistinguishMissingRetroactiveAndInvalidTimes() throws Exception {
        when(schedules.current(worker.id())).thenThrow(new WorkScheduleNotFoundException());
        when(schedules.assign(worker.id(), schedule, day)).thenThrow(new ScheduleConflictException("Vigencia retroactiva."));
        mvc.perform(get(scheduleUrl)).andExpect(status().isNotFound());
        mvc.perform(put(scheduleUrl).contentType(MediaType.APPLICATION_JSON).content(scheduleJson("08:00")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        mvc.perform(put(scheduleUrl).contentType(MediaType.APPLICATION_JSON).content(scheduleJson("08:00:30")))
                .andExpect(status().isBadRequest());
        mvc.perform(put(scheduleUrl).contentType(MediaType.APPLICATION_JSON).content(scheduleJson("19:00")))
                .andExpect(status().isBadRequest());
    }

    private String scheduleJson(String start) {
        return """
                {"startTime":"%s","endTime":"17:00","toleranceMinutes":5,"effectiveFrom":"%s"}
                """.formatted(start, day);
    }
}
