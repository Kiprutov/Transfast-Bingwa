package com.example.data

object DefaultBundleCatalog {
    fun createDefaults(): List<BundleRuleEntity> = listOf(
        BundleRuleEntity(
            priceKes = 19,
            bundleName = "1GB • 1 Hour",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 1
        ),
        BundleRuleEntity(
            priceKes = 20,
            bundleName = "250MB • 24 Hours",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,2,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 2
        ),
        BundleRuleEntity(
            priceKes = 21,
            bundleName = "200 SMS • 24 Hours",
            category = "SMS",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "5,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 3
        ),
        BundleRuleEntity(
            priceKes = 30,
            bundleName = "45 Mins • 3 Hours",
            category = "Minutes",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "4,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 4
        ),
        BundleRuleEntity(
            priceKes = 49,
            bundleName = "350MB • 7 Days",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "2,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 5
        ),
        BundleRuleEntity(
            priceKes = 50,
            bundleName = "1.5GB • 3 Hours",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,3,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 6
        ),
        BundleRuleEntity(
            priceKes = 55,
            bundleName = "1.25GB • Till Midnight",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,4,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 7
        ),
        BundleRuleEntity(
            priceKes = 99,
            bundleName = "1GB • 24 Hours",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,5,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 8
        ),
        BundleRuleEntity(
            priceKes = 150,
            bundleName = "2GB • 24 Hours",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "1,6,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 9
        ),
        BundleRuleEntity(
            priceKes = 250,
            bundleName = "2GB • 7 Days",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "2,2,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 10
        ),
        BundleRuleEntity(
            priceKes = 500,
            bundleName = "5GB • 30 Days",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "3,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 11
        ),
        BundleRuleEntity(
            priceKes = 999,
            bundleName = "15GB • 30 Days",
            category = "Data",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "3,2,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 12
        )
    ) + createPatamoreDefaults()

    fun createPatamoreDefaults(): List<BundleRuleEntity> = listOf(
        BundleRuleEntity(
            priceKes = 22,
            bundleName = "Patamore 250MB • 24Hr (Okoa-OK)",
            category = "Patamore",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "6,1,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 20
        ),
        BundleRuleEntity(
            priceKes = 52,
            bundleName = "Patamore 1GB • 24Hr (Okoa-OK)",
            category = "Patamore",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "6,2,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 21
        ),
        BundleRuleEntity(
            priceKes = 102,
            bundleName = "Patamore 2GB • 24Hr (Okoa-OK)",
            category = "Patamore",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "6,3,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 22
        ),
        BundleRuleEntity(
            priceKes = 255,
            bundleName = "Patamore 3GB • 7 Days (Okoa-OK)",
            category = "Patamore",
            ussdBaseCode = "*180*5#",
            ussdStepSequence = "6,4,{PHONE},1",
            executionMode = UssdExecutionMode.INTERACTIVE_MENU,
            sortOrder = 23
        )
    )
}
