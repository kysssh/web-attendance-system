package webattendance.presentation;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import webattendance.schedule.application.WorkScheduleAlreadyExistsException;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.presentation.WorkScheduleController;
import webattendance.worker.application.WorkerNotFoundException;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;
import webattendance.worker.presentation.WorkerController;

class WorkerScheduleHttpTest {
    private static final String WORKERS = "/api/v1/workers";
    private static final String SCHEDULE = "/api/v1/schedule";
    private static final String SCHEDULE_JSON = """
            {"startTime":"08:00","endTime":"17:00"}
            """;

    private final WorkerService workers = mock(WorkerService.class);
    private final WorkScheduleService schedules = mock(WorkScheduleService.class);
    private final org.springframework.test.web.servlet.MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new WorkerController(workers), new WorkScheduleController(schedules))
            .setControllerAdvice(new ApiErrors())
            .build();

    @Test
    void registrationRevealsTheInitialPasswordOnlyInTheCreatedResponse() throws Exception {
        var worker = new Worker(UUID.randomUUID(), "Ana Ejemplo", WorkerType.ADMINISTRATIVE);
        when(workers.register(worker.name(), worker.type()))
                .thenReturn(new WorkerService.Registration(worker, "example-one-time-secret"));
        when(workers.list()).thenReturn(List.of(worker));
        when(workers.find(worker.id())).thenReturn(worker);

        mvc.perform(post(WORKERS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana Ejemplo","type":"ADMINISTRATIVE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", WORKERS + "/" + worker.id()))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.initialPassword").value("example-one-time-secret"));

        mvc.perform(get(WORKERS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(worker.id().toString()))
                .andExpect(jsonPath("$[0].initialPassword").doesNotExist());

        mvc.perform(get(WORKERS + "/" + worker.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("ADMINISTRATIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.initialPassword").doesNotExist());
    }

    @Test
    void invalidAndMissingWorkersProduceClientErrors() throws Exception {
        var id = UUID.randomUUID();
        when(workers.find(id)).thenThrow(new WorkerNotFoundException());

        mvc.perform(post(WORKERS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","type":"TEACHER"}
                                """))
                .andExpect(status().isBadRequest());

        mvc.perform(get(WORKERS + "/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void scheduleCreationReadingAndUpdateUseHoursAndMinutes() throws Exception {
        var schedule = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
        when(schedules.create(schedule)).thenReturn(schedule);
        when(schedules.findCurrent()).thenReturn(Optional.of(schedule));
        when(schedules.update(schedule)).thenReturn(schedule);

        mvc.perform(post(SCHEDULE).contentType(MediaType.APPLICATION_JSON).content(SCHEDULE_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", SCHEDULE))
                .andExpect(jsonPath("$.startTime").value("08:00"));
        mvc.perform(get(SCHEDULE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endTime").value("17:00"));
        mvc.perform(put(SCHEDULE).contentType(MediaType.APPLICATION_JSON).content(SCHEDULE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("08:00"));
    }

    @Test
    void scheduleErrorsDistinguishMissingConflictAndInvalidTimes() throws Exception {
        var schedule = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
        when(schedules.findCurrent()).thenReturn(Optional.empty());
        when(schedules.update(schedule)).thenThrow(new WorkScheduleNotFoundException());
        when(schedules.create(schedule)).thenThrow(new WorkScheduleAlreadyExistsException());

        mvc.perform(get(SCHEDULE)).andExpect(status().isNotFound());
        mvc.perform(put(SCHEDULE).contentType(MediaType.APPLICATION_JSON).content(SCHEDULE_JSON))
                .andExpect(status().isNotFound());
        mvc.perform(post(SCHEDULE).contentType(MediaType.APPLICATION_JSON).content(SCHEDULE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mvc.perform(post(SCHEDULE).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startTime":"08:00:30","endTime":"17:00"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(put(SCHEDULE).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"startTime":"17:00","endTime":"08:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
