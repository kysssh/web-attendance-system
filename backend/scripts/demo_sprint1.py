"""Demostración HTTP del Sprint 1 con datos ficticios y una base de pruebas."""
import argparse
import base64
import csv
import getpass
import io
import json
import os
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from uuid import uuid4


def client(base_url, username, password):
    encoded = base64.b64encode(f"{username}:{password}".encode("utf-8")).decode("ascii")

    def call(path, method="GET", body=None, expected=200):
        headers = {"Authorization": f"Basic {encoded}"}
        if method in {"POST", "PUT", "PATCH"}:
            headers["X-Attendance-Request"] = "1"
        if body is not None:
            headers["Content-Type"] = "application/json"
        data = json.dumps(body).encode("utf-8") if body is not None else None
        request = Request(f"{base_url.rstrip('/')}{path}", data=data, headers=headers, method=method)
        try:
            with urlopen(request, timeout=20) as response:
                if response.status != expected:
                    raise RuntimeError(f"{method} {path}: se esperaba {expected}, se recibió {response.status}.")
                content = response.read()
                return content if response.headers.get_content_type() == "text/csv" else json.loads(content)
        except HTTPError as error:
            detail = error.read().decode("utf-8", errors="replace")
            raise RuntimeError(f"{method} {path}: HTTP {error.code}. {detail}") from None

    return call


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def create_scenario(call, day, actor):
    suffix = uuid4().hex[:8]
    fixtures = [
        ("Ana", "ADMINISTRATIVE", "08:00", "17:00", 0, "08:30", "17:40", False, False),
        ("Rosa", "TEACHER", "07:00", "14:00", 5, "07:04", "15:00", False, True),
        ("Luis", "LABORER", "09:00", "18:00", 0, "09:00", "16:30", True, False),
    ]
    workers = []
    schedules = []
    entries = []
    closed = []
    for first, category, start, end, tolerance, entry, exit_time, authorized, requested in fixtures:
        worker = call("/workers", "POST", {"firstNames": first, "lastNames": f"Ejemplo {suffix}", "type": category},
                      expected=201)
        schedule_path = f"/workers/{worker['id']}/schedule"
        assigned = call(schedule_path, "PUT", {"startTime": start, "endTime": end, "toleranceMinutes": tolerance,
                                              "effectiveFrom": day})
        require(call(schedule_path) == assigned, f"El horario vigente no coincide con el asignado a {first}.")
        opened = call("/attendance/check-in", "POST", {"workerId": worker["id"], "at": entry}, expected=201)
        require(opened["status"] == "OPEN" and opened["scheduleId"] == assigned["id"],
                f"La entrada de {first} no conserva el horario individual.")
        result = call("/attendance/check-out", "POST", {"attendanceId": opened["id"], "at": exit_time,
                                                       "earlyDepartureAuthorized": authorized,
                                                       "overtimeRequested": requested})
        workers.append(worker)
        schedules.append(assigned)
        entries.append(opened)
        closed.append(result)

    acceptance = {"presenceSeconds": 33000, "workedSeconds": 30300, "normalSeconds": 27900,
                  "lostSeconds": 1800, "potentialOvertimeSeconds": 2400}
    require(all(closed[0]["calculations"][key] == value for key, value in acceptance.items()),
            "El caso de 08:30 a 17:40 no coincide con los resultados requeridos.")
    require(closed[1]["calculations"]["recognizedOvertimeSeconds"] == 3600,
            "La asistencia docente no reconoció la hora solicitada.")
    require(closed[2]["calculations"]["unworkedAuthorizedSeconds"] == 5400
            and closed[2]["calculations"]["lostSeconds"] == 0,
            "La salida autorizada no registró los 90 minutos de tiempo no laborado.")
    corrected = call(f"/attendance/{closed[0]['id']}/marks", "PATCH",
                     {"field": "ENTRY", "at": "08:20", "reason": "Hora cotejada en la demostración"})
    require(corrected["corrected"] and corrected["corrections"][0]["correctedBy"] == actor["username"]
            and corrected["corrections"][0]["correctedByUserId"] == actor["id"],
            "El historial de la corrección no se devolvió.")
    return {"date": day, "workers": workers, "schedules": schedules, "entries": entries,
            "acceptance": closed[0], "closed": [corrected, *closed[1:]]}


def verify(call, scenario, output):
    day = scenario["date"]
    for worker, schedule, attendance in zip(scenario["workers"], scenario["schedules"], scenario["closed"]):
        worker_path = f"/workers/{worker['id']}"
        require(call(worker_path) == worker, "Ficha de demostración ausente o modificada.")
        require(schedule in call(f"{worker_path}/schedule/history"), "Versión de horario ausente.")
        require(call(f"/attendance/{attendance['id']}") == attendance,
                "Asistencia, cálculos o auditoría ausentes o modificados.")
    panel = call(f"/attendance?date={day}")
    report = call(f"/reports/daily?date={day}")
    require(report["rows"] == panel, "Las filas del reporte y del panel no coinciden.")
    for attendance in scenario["closed"]:
        row = next(row for row in panel if row["workerId"] == attendance["workerId"])
        require(row["status"] == "CLOSED" and row["calculations"] == attendance["calculations"],
                "Los cálculos del panel no coinciden con el detalle.")
    csv_bytes = call(f"/reports/daily.csv?date={day}")
    require(csv_bytes.startswith(b"\xef\xbb\xbf"), "El CSV no contiene BOM UTF-8.")
    csv_rows = list(csv.DictReader(io.StringIO(csv_bytes.decode("utf-8-sig")), delimiter=";"))
    require(len(csv_rows) == len(panel) + 1 and csv_rows[-1]["rowType"] == "TOTAL",
            "El CSV no contiene las filas y los totales esperados.")
    require(all(int(csv_rows[-1][key]) == value for key, value in report["totals"].items()),
            "Los totales del CSV y del JSON no coinciden.")
    (output / f"asistencia-{day}.csv").write_bytes(csv_bytes)
    (output / "reporte.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Panel y CSV comprobados para {day}. Filas cerradas incluidas: {report['finalizedRows']}.")
    for closed in scenario["closed"]:
        totals = closed["calculations"]
        print(f"{closed['workerType']}: trabajado {totals['workedSeconds']} s, extras reconocidas "
              f"{totals['recognizedOvertimeSeconds']} s, tiempo autorizado {totals['unworkedAuthorizedSeconds']} s.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080/api/v1")
    parser.add_argument("--username", default=os.environ.get("ATTENDANCE_ADMIN_USERNAME") or "admin")
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[2] / ".dev-tools" / "sprint1-demo")
    parser.add_argument("--verify-only", action="store_true", help="Comprueba el escenario guardado tras un reinicio.")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    state = args.output / "escenario.json"
    password = os.environ.get("ATTENDANCE_ADMIN_PASSWORD") or getpass.getpass(f"Contraseña de {args.username}: ")
    call = client(args.base_url, args.username, password)
    actor = call("/session")
    require(actor["role"] == "ADMINISTRATOR", "Se requiere acceso administrativo.")

    if args.verify_only:
        scenario = json.loads(state.read_text(encoding="utf-8"))
    else:
        lima_now = datetime.now(timezone(timedelta(hours=-5)))
        require((lima_now.hour, lima_now.minute) >= (17, 40),
                "Ejecuta el escenario con reloj de Lima a partir de las 17:40 o usa AttendanceFlowIT con reloj de pruebas.")
        scenario = create_scenario(call, lima_now.date().isoformat(), actor)
        state.write_text(json.dumps(scenario, ensure_ascii=False, indent=2), encoding="utf-8")
    verify(call, scenario, args.output)


if __name__ == "__main__":
    main()
