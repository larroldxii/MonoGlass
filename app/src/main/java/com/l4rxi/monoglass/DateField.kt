package com.l4rxi.monoglass

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The picker counts in UTC midnights, whatever the phone's time zone. */
internal fun pickerMillis(date:String):Long?=runCatching{LocalDate.parse(date.trim())}.getOrNull()
    ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
internal fun pickerDate(millis:Long):String=Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun CountdownDate(value:String,set:(String)->Unit){
    var open by rememberSaveable{mutableStateOf(false)}
    val date=runCatching{LocalDate.parse(value.trim())}.getOrNull()
    OutlinedButton({open=true},Modifier.fillMaxWidth().testTag("countdown_date")){
        Text(date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))?:"Choose a date")
    }
    if(!open)return
    val state=rememberDatePickerState(initialSelectedDateMillis=pickerMillis(value))
    DatePickerDialog(onDismissRequest={open=false},confirmButton={
        TextButton({state.selectedDateMillis?.let{set(pickerDate(it))};open=false},enabled=state.selectedDateMillis!=null){Text("Set date")}
    },dismissButton={TextButton({open=false}){Text("Cancel")}}){DatePicker(state,Modifier.verticalScroll(rememberScrollState()))}
}
