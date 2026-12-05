package com.gii.common.dto.course;

/** Local wall-clock times in the offering's timezone, independent of lesson publication. */
public record WeeklyClassTime(String dayOfWeek, String startsAt, String endsAt) {}
