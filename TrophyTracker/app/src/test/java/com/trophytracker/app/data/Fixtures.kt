package com.trophytracker.app.data

/**
 * PSN responses shaped like the ones documented by psn-api (field names and types as in its models),
 * with made-up games. Numbers that PSN sends as strings are strings here too.
 */
object Fixtures {
    const val SUMMARY = """{"accountId":"1234567890123456789","trophyLevel":"432","progress":61,"tier":5,
        "earnedTrophies":{"bronze":2054,"silver":585,"gold":186,"platinum":39}}"""

    const val SUMMARY_NUMERIC_LEVEL = """{"accountId":"1","trophyLevel":12,"progress":5,"tier":1,
        "earnedTrophies":{"bronze":3,"silver":0,"gold":0,"platinum":0}}"""

    const val PROFILE = """{"onlineId":"TestPlayer","aboutMe":"","avatars":[{"size":"s","url":"https://img/s.png"},
        {"size":"xl","url":"https://img/xl.png"},{"size":"m","url":"https://img/m.png"}],"languages":["en-US"],
        "isPlus":true,"isOfficiallyVerified":false,"isMe":true}"""

    fun titles(skyUpdated: String = "2026-12-05T21:14:07Z") = """{"trophyTitles":[
        {"npServiceName":"trophy2","npCommunicationId":"NPWR20001_00","trophySetVersion":"01.00",
         "trophyTitleName":"Sky Garden","trophyTitleIconUrl":"https://img/sky.png","trophyTitlePlatform":"PS5",
         "hasTrophyGroups":true,"definedTrophies":{"bronze":1,"silver":0,"gold":1,"platinum":1},"progress":4,
         "earnedTrophies":{"bronze":1,"silver":0,"gold":0,"platinum":0},"hiddenFlag":false,
         "lastUpdatedDateTime":"$skyUpdated"},
        {"npServiceName":"trophy","npCommunicationId":"NPWR10002_00","trophySetVersion":"01.00",
         "trophyTitleName":"Harbor Tales™","trophyTitleDetail":"An old one","trophyTitleIconUrl":"https://img/h.png",
         "trophyTitlePlatform":"PS3,PSVITA","hasTrophyGroups":false,
         "definedTrophies":{"bronze":2,"silver":1,"gold":0,"platinum":0},"progress":100,
         "earnedTrophies":{"bronze":2,"silver":1,"gold":0,"platinum":0},"hiddenFlag":false,
         "lastUpdatedDateTime":"2021-03-01T10:00:00.000Z"}
        ],"totalItemCount":2}"""

    const val SKY_USER_TROPHIES = """{"trophySetVersion":"01.00","hasTrophyGroups":true,
        "lastUpdatedDateTime":"2026-12-05T21:14:07Z","trophies":[
        {"trophyId":0,"trophyHidden":false,"earned":false,"trophyType":"platinum","trophyRare":0,"trophyEarnedRate":"3.1"},
        {"trophyId":1,"trophyHidden":false,"earned":true,"earnedDateTime":"2026-12-05T21:14:07Z","trophyType":"bronze",
         "trophyRare":3,"trophyEarnedRate":"88.2"},
        {"trophyId":2,"trophyHidden":true,"earned":false,"trophyType":"gold","trophyRare":1,"trophyEarnedRate":"12.0",
         "progress":"3","progressRate":30,"progressedDateTime":"2026-12-05T21:00:00Z","trophyProgressTargetValue":"10"}
        ],"rarestTrophies":[{"trophyId":0,"trophyHidden":false,"earned":false,"trophyType":"platinum","trophyRare":0,
        "trophyEarnedRate":"3.1"}],"totalItemCount":3}"""

    const val HARBOR_USER_TROPHIES = """{"trophySetVersion":"01.00","hasTrophyGroups":false,
        "lastUpdatedDateTime":"2021-03-01T10:00:00.000Z","trophies":[
        {"trophyId":0,"trophyHidden":false,"earned":true,"earnedDateTime":"2021-02-27T20:00:00Z","trophyType":"bronze","trophyRare":3,"trophyEarnedRate":"70.5"},
        {"trophyId":1,"trophyHidden":false,"earned":true,"earnedDateTime":"2021-02-28T20:00:00Z","trophyType":"bronze","trophyRare":2,"trophyEarnedRate":"40.0"},
        {"trophyId":2,"trophyHidden":false,"earned":true,"earnedDateTime":"2021-03-01T10:00:00Z","trophyType":"silver","trophyRare":0,"trophyEarnedRate":"0.8"}
        ],"totalItemCount":3}"""

    const val SKY_DEFINITIONS = """{"trophySetVersion":"01.00","hasTrophyGroups":true,"trophies":[
        {"trophyId":0,"trophyHidden":false,"trophyType":"platinum","trophyName":"Head Gardener","trophyDetail":"Earn all trophies.",
         "trophyIconUrl":"https://img/t0.png","trophyGroupId":"default"},
        {"trophyId":1,"trophyHidden":false,"trophyType":"bronze","trophyName":"First Sprout","trophyDetail":"Plant a seed.",
         "trophyIconUrl":"https://img/t1.png","trophyGroupId":"default"},
        {"trophyId":2,"trophyHidden":true,"trophyType":"gold","trophyName":"Night Bloom","trophyDetail":"Collect 10 moon petals.",
         "trophyIconUrl":"https://img/t2.png","trophyGroupId":"001","trophyProgressTargetValue":"10"}
        ],"totalItemCount":3}"""

    const val SKY_GROUPS = """{"trophySetVersion":"01.00","trophyTitleName":"Sky Garden","trophyTitleIconUrl":"https://img/sky.png",
        "trophyTitlePlatform":"PS5","definedTrophies":{"bronze":1,"silver":0,"gold":1,"platinum":1},"trophyGroups":[
        {"trophyGroupId":"default","trophyGroupName":"Sky Garden","trophyGroupIconUrl":"https://img/g0.png",
         "definedTrophies":{"bronze":1,"silver":0,"gold":0,"platinum":1}},
        {"trophyGroupId":"001","trophyGroupName":"Moonlight Expansion","trophyGroupIconUrl":"https://img/g1.png",
         "definedTrophies":{"bronze":0,"silver":0,"gold":1,"platinum":0}}]}"""

    const val PLAYED = """{"titles":[{"titleId":"PPSA01325_00","name":"Sky Garden","localizedName":"Sky Garden",
        "imageUrl":"https://img/p.png","localizedImageUrl":"https://img/p.png","category":"ps5_native_game",
        "service":"none_purchased","playCount":12,"concept":{"id":10000,"titleIds":["PPSA01325_00","PPSA01326_00"],
        "name":"Sky Garden","media":{"audios":[],"videos":[],"images":[{"url":"https://img/m.png","format":"UNKNOWN",
        "type":"MASTER"}]},"genres":["ACTION"]},"media":{},"firstPlayedDateTime":"2026-11-01T18:00:00.000Z",
        "lastPlayedDateTime":"2026-12-05T22:00:00.000Z","playDuration":"PT12H34M56S"}],"totalItemCount":1}"""

    const val PRESENCE_PLAYING = """{"basicPresence":{"availability":"availableToPlay",
        "primaryPlatformInfo":{"onlineStatus":"online","platform":"PS5","lastOnlineDate":"2026-12-05T22:00:00.000Z"},
        "gameTitleInfoList":[{"npTitleId":"PPSA01325_00","titleName":"Sky Garden","format":"PS5","launchPlatform":"PS5",
        "conceptIconUrl":"https://img/c.png"}]}}"""

    const val TITLE_ID_LOOKUP = """{"titles":[{"npTitleId":"PPSA01325_00","trophyTitles":[
        {"npServiceName":"trophy2","npCommunicationId":"NPWR20001_00","trophySetVersion":"01.00",
         "trophyTitleName":"Sky Garden","trophyTitlePlatform":"PS5","hasTrophyGroups":true,
         "definedTrophies":{"bronze":1,"silver":0,"gold":1,"platinum":1},"progress":4,
         "earnedTrophies":{"bronze":1,"silver":0,"gold":0,"platinum":0},"hiddenFlag":false,
         "lastUpdatedDateTime":"2026-12-05T21:14:07Z"}]}]}"""

    const val TOKENS = """{"access_token":"access-1","token_type":"bearer","expires_in":3599,"scope":"psn:mobile.v2.core psn:clientapp",
        "id_token":"id","refresh_token":"refresh-1","refresh_token_expires_in":5183999}"""
}
