package app.hammock.data.remote

/** Trimmed but realistic API responses. Tests never call the real APIs. */
object Fixtures {
    const val TMDB_MULTI = """
    {"page":1,"total_results":3,"results":[
      {"id":603,"media_type":"movie","title":"The Matrix","release_date":"1999-03-30",
       "poster_path":"/f89U3ADr1oiB1s9GkdPOEpXUk5H.jpg","overview":"Neo learns the truth.","genre_ids":[28,878],
       "popularity":80.1},
      {"id":6384,"media_type":"person","name":"Keanu Reeves","profile_path":"/x.jpg"},
      {"id":95396,"media_type":"tv","name":"Severance","first_air_date":"","poster_path":null,"overview":""}
    ]}
    """

    const val TMDB_MOVIE = """
    {"id":603,"title":"The Matrix","release_date":"1999-03-30","poster_path":"/m.jpg","overview":"x",
     "runtime":136,"genres":[{"id":28,"name":"Action"},{"id":878,"name":"Science Fiction"}],
     "production_companies":[{"id":79,"name":"Village Roadshow Pictures"},{"id":372,"name":"Groucho II"}],
     "status":"Released","budget":63000000}
    """

    const val TMDB_MOVIE_EXTRAS = """
    {"id":603,"title":"The Matrix","vote_average":8.267,"vote_count":29524,
     "recommendations":{"page":1,"results":[
       {"id":604,"media_type":"movie","title":"The Matrix Reloaded","release_date":"2003-05-15",
        "poster_path":"/r.jpg","vote_average":7.1,"vote_count":11000},
       {"id":7,"media_type":"movie","title":"Barely Seen","vote_average":10.0,"vote_count":1}]}}
    """

    /** /discover doesn't say what its results are. */
    const val TMDB_DISCOVER_TV = """
    {"page":2,"total_pages":3,"total_results":41,"results":[
       {"id":84958,"name":"Loki","first_air_date":"2021-06-09","vote_average":8.2,"vote_count":13005}]}
    """

    const val TMDB_TV_MAKERS = """
    {"id":84958,"name":"Loki","networks":[{"id":2739,"name":"Disney+"}],
     "production_companies":[{"id":420,"name":"Marvel Studios"},{"id":176762,"name":"Kevin Feige Productions"}]}
    """

    const val TMDB_TV_SAME_MAKER = """
    {"id":1,"name":"X","networks":[{"id":49,"name":"HBO"}],"production_companies":[{"id":3268,"name":"HBO"}]}
    """

    const val IGDB_SIMILAR = """
    [{"id":1026,"similar_games":[
       {"id":7346,"name":"Okami","cover":{"id":5,"image_id":"co1"},"first_release_date":1145491200}]}]
    """

    const val TMDB_TV = """
    {"id":95396,"name":"Severance","first_air_date":"2022-02-17","poster_path":"/s.jpg","overview":"Work.",
     "episode_run_time":[],"genres":[{"id":18,"name":"Drama"}],"networks":[{"id":2552,"name":"Apple TV+"}],
     "number_of_episodes":19,"number_of_seasons":2,
     "seasons":[{"season_number":0,"episode_count":1,"air_date":null},
                {"season_number":1,"episode_count":9,"air_date":"2022-02-17"},
                {"season_number":2,"episode_count":10,"air_date":"2025-01-17"}],
     "last_episode_to_air":{"season_number":2,"episode_number":10,"air_date":"2025-03-21","runtime":50},
     "next_episode_to_air":{"season_number":3,"episode_number":1,"air_date":"2027-01-16"},
     "status":"Returning Series"}
    """

    const val TMDB_SEASON = """
    {"season_number":1,"episodes":[
      {"season_number":1,"episode_number":1,"name":"Good News About Hell","air_date":"2022-02-17"},
      {"season_number":1,"episode_number":2,"name":"Half Loop","air_date":""}
    ]}
    """

    const val IGDB_GAMES = """
    [{"id":1026,"name":"The Legend of Zelda: Breath of the Wild","cover":{"id":1,"image_id":"co3p2d"},
      "first_release_date":1488499200,"genres":[{"id":31,"name":"Adventure"},{"id":12,"name":"Role-playing (RPG)"}],
      "summary":"Step into a world.","platforms":[130,41],
      "involved_companies":[{"id":1,"company":{"id":70,"name":"Nintendo"},"developer":false},
                            {"id":2,"company":{"id":9,"name":"Nintendo EPD"},"developer":true}]},
     {"id":99,"name":""}]
    """

    const val OL_SEARCH = """
    {"numFound":2,"docs":[
      {"key":"/works/OL27448W","title":"The Lord of the Rings","author_name":["J.R.R. Tolkien"],
       "first_publish_year":1954,"cover_i":9255566,"isbn":["9780618640157"],"number_of_pages_median":1193},
      {"key":"/works/OL1W","title":"Coverless","isbn":["9780000000001"]}
    ]}
    """

    const val OL_TRENDING = """
        {"query":"/trending/weekly","works":[{"key":"/works/OL17930368W","title":"Atomic Habits",
        "author_name":["James Clear"],"cover_i":12539702,"first_publish_year":2016,"edition_count":42,
        "editions":{"numFound":1,"docs":[]}}]}
    """

    const val OL_WORK_OBJECT_DESCRIPTION = """
    {"key":"/works/OL27448W","title":"The Lord of the Rings",
     "description":{"type":"/type/text","value":"A hobbit's long walk."},
     "subjects":["Fiction","Fantasy","Middle Earth","Quests","Rings"],"covers":[9255566],
     "first_publish_date":"October 1954"}
    """

    const val OL_WORK_STRING_DESCRIPTION = """
    {"key":"/works/OL1W","title":"Coverless","description":"Plain description.","covers":[-1]}
    """
}
