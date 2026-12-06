
                ListItem(
                    headlineContent = { Text("${notif.symbol} - ${notif.timeframe}") },
                    supportingContent = { Text("Alarm: ${notif.alarmName}") },
                    modifier = Modifier.clickable { onOpenChart(notif.symbol, notif.timeframe) }
                )
