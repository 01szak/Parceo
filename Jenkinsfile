pipeline {
    agent any

    parameters {
        choice(name: 'PROFILE', choices: ['stage', 'prod', 'migration-test'], description: 'Target environment')
    }

    tools {
        maven 'maven'
        jdk 'jdk25'
        nodejs 'NodeJS_24'
    }

    environment {
        APP_NAME        = "parceo"
        SPRING_PROFILE  = "${params.PROFILE}"

        // Backend
        EXTERNAL_PORT   = "${params.PROFILE == 'prod' ? '6000' : '6001'}"
        LOCAL_PATH      = "/var/www/backend/parceo-${params.PROFILE}"
        DB_NAME         = "parceo_${params.PROFILE}"
        DUMPS_DIR       = "/home/camper_park/backups"
        NOVU_SERVER_URL = "http://api:3000"

        // Frontend
        TARGET_DIR      = "/var/www/html/parceo/${params.PROFILE == 'prod' ? 'prod' : 'stage'}"
    }

    stages {
        stage('Initialize') {
            steps {
                sh '''
                    echo "Environment: ${SPRING_PROFILE}"
                    java --version
                    mvn --version
                    node --version
                    npm --version
                '''
            }
        }

        // ---------- Backend ----------

        stage('Backend: Build') {
            steps {
                dir('backend') {
                    withEnv(['SPRING_PROFILES_ACTIVE=test']) {
                        sh 'mvn clean verify'
                    }
                }
            }
        }

        stage('Backend: Prepare Migration Dump') {
            steps {
                script {
                    def latestFolder = sh(
                        script: """
                            ls -1 ${DUMPS_DIR} | \
                            grep -E '^[0-9]{2}-[0-9]{2}-[0-9]{4}_[0-9]{2}-[0-9]{2}-[0-9]{2}\$' | \
                            awk -F'[-_]' '{print \$3\$2\$1\$4\$5\$6 \" \" \$0}' | \
                            sort -rn | head -n 1 | cut -d' ' -f2-
                        """,
                        returnStdout: true
                    ).trim()

                    if (latestFolder == "") {
                        error "No backup folder found in ${DUMPS_DIR}!"
                    }

                    def latestFile = sh(
                        script: "ls ${DUMPS_DIR}/${latestFolder}/*.sql.gz | head -n 1",
                        returnStdout: true
                    ).trim()

                    if (latestFile == "") {
                        error "No .sql.gz file found in folder ${latestFolder}!"
                    }

                    env.DB_DUMP_SOURCE = latestFile
                    echo "Selected dump file: ${env.DB_DUMP_SOURCE}"
                }
            }
        }

        stage('Backend: Deploy (Docker Compose)') {
            steps {
                dir('backend') {
                    withCredentials([
                        usernamePassword(credentialsId: "parceo_db_${SPRING_PROFILE}", passwordVariable: 'DB_PASSWORD', usernameVariable: 'DB_USER'),
                        string(credentialsId: "${SPRING_PROFILE}-parceo-db-root-pass", variable: 'DB_ROOT_PASSWORD'),
                        file(credentialsId: "${SPRING_PROFILE}-parceo_RSA_private-key", variable: 'RSA_FILE'),
                        file(credentialsId: "${SPRING_PROFILE}-parceo-RSA-key", variable: 'RSA_PUB_FILE'),
                        string(credentialsId: "novu_api_key", variable: 'NOVU_SECRET_KEY')
                    ]) {
                        sh '''
                            export RSA_PRIVATE_PATH=$RSA_FILE
                            export RSA_PUBLIC_PATH=$RSA_PUB_FILE

                            echo "Managing environment with Docker Compose..."

                            docker compose -p "parceo-${SPRING_PROFILE}" -f compose-prod.yaml down
                            docker compose -p "parceo-${SPRING_PROFILE}" -f compose-prod.yaml up --build -d
                        '''
                    }
                }
            }
        }

        // ---------- Frontend ----------

        stage('Frontend: Build') {
            steps {
                dir('frontend') {
                    sh '''
                        npm install
                        npm run build
                    '''
                }
            }
        }

        stage('Frontend: Deploy') {
            steps {
                dir('frontend') {
                    sh """
                        mkdir -p ${TARGET_DIR}
                        rm -rf ${TARGET_DIR}/*
                        cp -r dist/browser/* ${TARGET_DIR}/
                    """
                }
            }
        }
    }

    post {
        always {
            sh 'docker image prune -f || true'
            cleanWs()
        }
        success {
            echo "Deployed to environment ${params.PROFILE}."
        }
        failure {
            echo "Deployment failed. Check the Jenkins logs."
        }
    }
}
