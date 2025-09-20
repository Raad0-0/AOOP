const pool = require('./db/db.js');
pool.query('SELECT NOW()', (err, res) =>{

    if(err){
    console.error('Database connected error: ', err)
    }
    else if(!res || !res.row || res.row.length === 0){
    console.error('Query retuened no row', res);
    }
    else{
    console.log('Database response: ', res.row[0]);
    }
    pool.end();
});
