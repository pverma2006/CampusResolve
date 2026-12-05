package com.campusresolve.dto.importer;

import java.util.List;

/** Upload summary: Total Rows Read, Created, Skipped / Errors, and per-row messages. */
public record StudentImportResult(String fileName,
                                  int totalRowsRead,
                                  int created,
                                  int skipped,
                                  int errors,
                                  List<String> missingColumns,
                                  List<ImportRowResult> rows) {
}
