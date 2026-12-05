package com.campusresolve.dto.importer;

/** One spreadsheet row's outcome. rowNumber is the 1-based Excel row (header = row 1). */
public record ImportRowResult(int rowNumber,
                              String name,
                              String rollNo,
                              String email,
                              String branch,
                              Outcome outcome,
                              String message) {

    public enum Outcome { CREATED, SKIPPED, ERROR }
}
